package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileBatchCustInfoResult;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileCustomerProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileExposureProjection;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 客户舆情排查宽表查询服务实现
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RiskProfileSnapshotServiceImpl implements RiskProfileSnapshotService {

    /** 单次 SQL IN 子句分批大小，避免超长 SQL 触发数据库参数限制。 */
    private static final int BATCH_CHUNK_SIZE = 200;

    private final BsgNewsCustProfileSnapshotMapper riskProfileSnapshotMapper;

    @Override
    public List<RiskProfileCustomerItem> searchByIndustryKeyword(String keyword) {
        if (StrUtil.isBlank(keyword)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // 去除首尾空白，避免传入 " 制造业 " 这类带空格的检索词导致 LIKE 匹配不到
        String trimmedKeyword = StrUtil.trim(keyword);
        log.info("客户舆情快照按行业检索词查询，keyword：{}", trimmedKeyword);
        List<RiskProfileCustomerProjection> projections = riskProfileSnapshotMapper.findByIndustryKeyword(trimmedKeyword);
        if (CollUtil.isEmpty(projections)) {
            return Collections.emptyList();
        }
        return projections.stream()
                .map(p -> RiskProfileCustomerItem.builder()
                        .custNo(p.getCustNo())
                        .custName(p.getCustName())
                        .industryAgg(p.getIndustryAgg())
                        .build())
                .toList();
    }

    @Override
    public List<RiskProfileCustInfo> queryCustInfoByCustNo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        String trimmedCustNo = StrUtil.trim(custNo);
        log.info("客户舆情快照按客户号查询客户信息，custNo：{}", trimmedCustNo);
        List<RiskProfileExposureProjection> projections = riskProfileSnapshotMapper.queryCustInfoByCustNo(trimmedCustNo);
        if (CollUtil.isEmpty(projections)) {
            return Collections.emptyList();
        }
        return projections.stream()
                .map(p -> RiskProfileCustInfo.builder()
                        .custNo(p.getCustNo())
                        .custName(p.getCustName())
                        .industryAgg(p.getIndustryAgg())
                        .nodeName(p.getNodeName())
                        .teamName(p.getTeamName())
                        .busiType(p.getBusiType())
                        .usedAmt(p.getUsedAmt())
                        .bizLine(p.getBizLine())
                        .guarMode(p.getGuarMode())
                        .build())
                .toList();
    }

    @Override
    public RiskProfileBatchCustInfoResult batchQueryCustInfoByCustNos(List<String> custNos) {
        if (CollUtil.isEmpty(custNos)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        Set<String> normalized = new TreeSet<>();
        for (String raw : custNos) {
            String trimmed = StrUtil.trim(raw);
            if (StrUtil.isNotBlank(trimmed)) {
                normalized.add(trimmed);
            }
        }
        if (normalized.isEmpty()) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }

        List<String> sortedIds = new ArrayList<>(normalized);
        log.info("客户舆情快照批量按客户号查询客户信息，去重后 count={}", sortedIds.size());
        List<RiskProfileCustInfo> records = new ArrayList<>();
        Set<String> foundIds = new LinkedHashSet<>();

        for (int start = 0; start < sortedIds.size(); start += BATCH_CHUNK_SIZE) {
            int end = Math.min(start + BATCH_CHUNK_SIZE, sortedIds.size());
            List<String> chunk = sortedIds.subList(start, end);
            List<BsgNewsCustProfileSnapshotEntity> entities = riskProfileSnapshotMapper.batchQueryByCustNos(chunk);
            if (CollUtil.isEmpty(entities)) {
                continue;
            }
            for (BsgNewsCustProfileSnapshotEntity entity : entities) {
                if (entity == null || StrUtil.isBlank(entity.getCustNo())) {
                    continue;
                }
                foundIds.add(entity.getCustNo());
                records.add(RiskProfileCustInfo.builder()
                        .custNo(entity.getCustNo())
                        .custName(entity.getCustName())
                        .industryAgg(entity.getIndustryAgg())
                        .nodeName(entity.getNodeName())
                        .teamName(entity.getTeamName())
                        .busiType(entity.getBusiType())
                        .usedAmt(entity.getUsedAmt())
                        .bizLine(entity.getBizLine())
                        .guarMode(entity.getGuarMode())
                        .build());
            }
        }

        records.sort(Comparator.comparing(RiskProfileCustInfo::getCustNo, Comparator.nullsLast(String::compareTo)));
        List<String> notFound = sortedIds.stream().filter(id -> !foundIds.contains(id)).toList();
        return RiskProfileBatchCustInfoResult.builder()
                .requestedCount(sortedIds.size())
                .foundCount(foundIds.size())
                .records(records)
                .notFoundCustNos(notFound)
                .build();
    }
}
