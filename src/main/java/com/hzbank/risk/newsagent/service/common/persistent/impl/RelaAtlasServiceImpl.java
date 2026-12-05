package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.client.forest.common.RelaAtlasClient;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasEdge;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasNode;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasResponse;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * 关联图谱查询服务实现
 *
 * @author cbow
 */
@Slf4j
@Service(value = "relaAtlasService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RelaAtlasServiceImpl implements RelaAtlasService {

    /**
     * 系统中文名，用于异常提示
     */
    private static final String SYSTEM = "关联图谱查询";

    /** 批量核对本地宽表快照时的分批上限。 */
    private static final int SNAPSHOT_CHECK_CHUNK_SIZE = 200;

    private final RelaAtlasClient relaAtlasClient;

    private final BsgNewsCustProfileSnapshotMapper riskProfileSnapshotMapper;

    @Override
    public RelaAtlasReturnObject queryRelaData(RelaAtlasQueryRequest request) {
        if (Objects.isNull(request) || StrUtil.isBlank(request.getObjId())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // 查询层级固定为3、最小股权比例默认0.05、不剔除行外客户（0），均不对外暴露
        request.setLevel("3");
        request.setMinConProp("0.05");
        request.setMyBankFlag("0");
        log.info("关联图谱查询请求报文：{}", JSON.toJSONString(request));
        ForestResponse<RelaAtlasResponse> forestResponse = relaAtlasClient.queryRelaData(request);
        RelaAtlasResponse response = parseForestResponse(forestResponse);
        if (Objects.isNull(response)) {
            return buildEmptyResult("当前客户无关联图谱信息，无需重复调用，请继续后面的流程");
        }
        if (!Boolean.TRUE.equals(response.getSuccessed())) {
            log.error("关联图谱查询调用失败，objId：{}，exceptionCode：{}，exceptionMsg：{}",
                    request.getObjId(), response.getExceptionCode(), response.getExceptionMsg());
            return buildEmptyResult("当前客户无关联图谱信息，无需重复调用，请继续后面的流程");
        }
        RelaAtlasReturnObject returnObject = response.getReturnObject();
        if (returnObject == null) {
            return buildEmptyResult("当前客户无关联图谱信息，无需重复调用，请继续后面的流程");
        }
        enrichDeterministicGraphMetadata(request.getObjId().trim(), returnObject);
        return returnObject;
    }

    /**
     * 对图谱节点和边做确定性后处理：
     * <ul>
     *   <li>从中心客户号执行确定性 BFS，计算每个节点的 {@code hopDistance}、{@code suggestedConductionType} 与 {@code shortestPathSummary}；</li>
     *   <li>批量比对 {@code bsg_news_cust_profile_snapshot} 填充 {@code inRiskProfileSnapshot}，保留行外中间节点同时防误判；</li>
     *   <li>对 {@code nodes} 和 {@code edges} 施加确定性稳定排序，消除上游返回顺序抖动。</li>
     * </ul>
     */
    void enrichDeterministicGraphMetadata(String centerObjId, RelaAtlasReturnObject result) {
        List<RelaAtlasNode> nodes = result.getNodes() == null ? new ArrayList<>() : new ArrayList<>(result.getNodes());
        List<RelaAtlasEdge> edges = result.getEdges() == null ? new ArrayList<>() : new ArrayList<>(result.getEdges());

        // 1. 先按稳定键排序边，保证构建邻接表与 BFS 遍历顺序 100% 确定
        edges.sort(
                Comparator.comparing((RelaAtlasEdge e) -> safe(e.getFromId()))
                        .thenComparing(e -> safe(e.getToId()))
                        .thenComparing(e -> safe(e.getEdgeLabel()))
                        .thenComparing(e -> safe(e.getEdgeLabelDetail())));

        // 2. 构建无向邻接表并执行确定性 BFS
        Map<String, List<NeighborEdge>> adjacency = new LinkedHashMap<>();
        for (RelaAtlasEdge edge : edges) {
            if (edge == null || StrUtil.isBlank(edge.getFromId()) || StrUtil.isBlank(edge.getToId())) {
                continue;
            }
            String from = edge.getFromId().trim();
            String to = edge.getToId().trim();
            String label = buildEdgeDescription(edge);
            adjacency.computeIfAbsent(from, k -> new ArrayList<>()).add(new NeighborEdge(to, label));
            adjacency.computeIfAbsent(to, k -> new ArrayList<>()).add(new NeighborEdge(from, label));
        }
        for (List<NeighborEdge> neighbors : adjacency.values()) {
            neighbors.sort(
                    Comparator.comparing(NeighborEdge::targetId).thenComparing(NeighborEdge::label));
        }

        Map<String, Integer> distances = new HashMap<>();
        Map<String, String> pathSummaries = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        distances.put(centerObjId, 0);
        pathSummaries.put(centerObjId, "中心主体");
        queue.add(centerObjId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            int curDist = distances.get(current);
            String curSummary = pathSummaries.get(current);
            for (NeighborEdge neighbor : adjacency.getOrDefault(current, List.of())) {
                if (distances.containsKey(neighbor.targetId())) {
                    continue;
                }
                int nextDist = curDist + 1;
                distances.put(neighbor.targetId(), nextDist);
                String nextSummary = curDist == 0
                        ? neighbor.label()
                        : curSummary + " -> " + neighbor.label();
                pathSummaries.put(neighbor.targetId(), nextSummary);
                queue.add(neighbor.targetId());
            }
        }

        // 3. 批量核对哪些节点在我行排查宽表快照中（降级安全：若查询异常则置 null 不阻断主流程）
        Set<String> snapshotCustNos = resolveSnapshotCustNos(nodes);

        // 4. 填充确定性节点元数据并按 (hopDistance ASC, custNo ASC) 稳定排序
        for (RelaAtlasNode node : nodes) {
            if (node == null) {
                continue;
            }
            String custNo = StrUtil.trim(node.getCustNo());
            Integer hop = custNo == null ? null : distances.get(custNo);
            int effectiveHop = hop == null ? -1 : hop;
            node.setHopDistance(effectiveHop);
            node.setSuggestedConductionType(resolveConductionType(effectiveHop));
            node.setShortestPathSummary(
                    custNo == null ? null : pathSummaries.getOrDefault(custNo, "未连通中心主体"));
            if (snapshotCustNos != null && StrUtil.isNotBlank(custNo)) {
                node.setInRiskProfileSnapshot(snapshotCustNos.contains(custNo));
            }
        }

        nodes.sort(
                Comparator.comparingInt(
                                (RelaAtlasNode n) -> {
                                    Integer h = n == null ? null : n.getHopDistance();
                                    return (h == null || h < 0) ? Integer.MAX_VALUE : h;
                                })
                        .thenComparing(n -> n == null ? "" : safe(n.getCustNo())));

        result.setNodes(nodes);
        result.setEdges(edges);
    }

    /** 批量查询节点客户号是否存在于本地宽表快照中；若查询失败返回 null 以安全降级。 */
    private Set<String> resolveSnapshotCustNos(List<RelaAtlasNode> nodes) {
        if (CollUtil.isEmpty(nodes) || riskProfileSnapshotMapper == null) {
            return null;
        }
        Set<String> allCustNos = new TreeSet<>();
        for (RelaAtlasNode node : nodes) {
            if (node != null && StrUtil.isNotBlank(node.getCustNo())) {
                allCustNos.add(node.getCustNo().trim());
            }
        }
        if (allCustNos.isEmpty()) {
            return Collections.emptySet();
        }
        try {
            List<String> sorted = new ArrayList<>(allCustNos);
            Set<String> found = new HashSet<>();
            for (int start = 0; start < sorted.size(); start += SNAPSHOT_CHECK_CHUNK_SIZE) {
                int end = Math.min(start + SNAPSHOT_CHECK_CHUNK_SIZE, sorted.size());
                List<BsgNewsCustProfileSnapshotEntity> matched =
                        riskProfileSnapshotMapper.batchQueryByCustNos(sorted.subList(start, end));
                if (CollUtil.isNotEmpty(matched)) {
                    for (BsgNewsCustProfileSnapshotEntity entity : matched) {
                        if (entity != null && StrUtil.isNotBlank(entity.getCustNo())) {
                            found.add(entity.getCustNo().trim());
                        }
                    }
                }
            }
            return found;
        } catch (Exception e) {
            log.warn("关联图谱节点批量核对本地宽表快照失败，已降级跳过 inRiskProfileSnapshot 标记", e);
            return null;
        }
    }

    /** 基于最短跳数映射确定性建议传导类型。 */
    private static String resolveConductionType(int hopDistance) {
        if (hopDistance == 0) {
            return "直接";
        }
        if (hopDistance == 1) {
            return "间接";
        }
        if (hopDistance >= 2) {
            return "传导";
        }
        return null;
    }

    /** 组装单条边的确定性可读标签。 */
    private static String buildEdgeDescription(RelaAtlasEdge edge) {
        String detail = StrUtil.trim(edge.getEdgeLabelDetail());
        if (StrUtil.isNotBlank(detail)) {
            return detail;
        }
        String label = StrUtil.trim(edge.getEdgeLabel());
        return StrUtil.isNotBlank(label) ? label : "关联";
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record NeighborEdge(String targetId, String label) {}

    /**
     * 解析 Forest 响应，处理异常情况
     */
    private RelaAtlasResponse parseForestResponse(ForestResponse<RelaAtlasResponse> forestResponse) {
        try {
            return ErrorMessageUtils.getResultFromForestResponse(forestResponse, SYSTEM);
        } catch (CustomException e) {
            log.warn("关联图谱查询 Forest 调用失败，返回空数据", e);
            return null;
        }
    }

    /**
     * 构建空结果返回
     */
    private RelaAtlasReturnObject buildEmptyResult(String message) {
        String dataDate = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        return RelaAtlasReturnObject.builder()
                .nodes(new ArrayList<>())
                .edges(new ArrayList<>())
                .dataDate(dataDate)
                .level(0)
                .message(message)
                .build();
    }

}
