package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerUidView;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolReportCreateRequest;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolCustomersMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolReportMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.PatrolCustomerUidTitleProjection;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.platform.TitleGenerateService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.IdGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 舆情排查 - 分析报表与排查名单落标（新增）服务实现
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsPatrolServiceImpl implements NewsPatrolService {

    private final BsgNewsPatrolReportMapper reportMapper;
    private final BsgNewsPatrolCustomersMapper customerMapper;
    private final BsgNewsCustProfileSnapshotMapper snapshotMapper;
    private final JngChatMessageMapper chatMessageMapper;
    private final TitleGenerateService titleGenerateService;

    /**
     * used_amt 降序且 NULL 排最后的 SQL 表达式（用于 orderBy 自定义排序）。
     * <p>
     * 使用 CASE 表达式实现：先将 NULL 标记为最大值排最后，再按 used_amt DESC 真正降序。
     */
    private static final String USED_AMT_NULL_SORT_SQL = "CASE WHEN used_amt IS NULL THEN 1 ELSE 0 END";

    /**
     * 客户明细批量落库的分片大小。
     * <p>
     * 每批最多处理 500 个客户：批内一次 IN 查快照 + 一次多 VALUES 批量 INSERT。
     * customers.size() ≤ 500 时恰好 1 批；&gt; 500 时按此值切片分批。
     * 关联关系及路径按 utf8mb4 最多新增约 5 KB/行，缩小批次以控制报文大小和占位符数量。
     */
    private static final int CUSTOMER_BATCH_SIZE = 500;

    /** 同一事务保存报表和分批写入的排查名单。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveData(NewsPatrolReportCreateRequest request) {
        if (request == null) {
            log.warn("[riskPatrol] saveData 收到空请求体，拒绝落库");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // warningDate 为客户表 NOT NULL 字段来源，前置校验避免整批插入时爆约束
        if (request.getWarningDate() == null) {
            log.warn("[riskPatrol] saveData warningDate 为空，拒绝落库");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "warningDate");
        }

        int customerSize = request.getCustomers() == null ? 0 : request.getCustomers().size();
        log.info(
                "[riskPatrol] 开始落库 reportTitle={} warningDate={} sourceBatchNo={} sessionId={} customersSize={}",
                request.getReportTitle(), request.getWarningDate(),
                request.getSourceBatchNo(), request.getSessionId(), customerSize);
        if (StrUtil.isBlank(request.getSessionId())) {
            // sessionId 可选，旧调用不传时列值为 NULL；打 warn 便于排查溯源断链。
            log.warn("[riskPatrol] 本次落库未携带 sessionId（智能体会话ID），session_id 将为 NULL");
        }
        if (customerSize == 0) {
            // 客户名单可空（"消息不属实"场景），但本流程正常应携带名单；打 warn 便于区分空名单与丢数据。
            log.warn("[riskPatrol] 本次落库未携带任何客户明细（customers 为空），仅落报表行");
        }

        LocalDateTime now = LocalDateTime.now();

        // 记录唯一标识：本报表及其随附客户名单整批共用同一业务编码（patrol-yyyyMMdd-xxxxxxxxxxxx）
        String uid = IdGenerator.patrolUid();

        // 组装报表实体，除自增主键 id 外其余字段均可由请求赋值
        BsgNewsPatrolReportEntity report = new BsgNewsPatrolReportEntity();
        report.setUid(uid);
        report.setSessionId(trimToNull(request.getSessionId()));
        report.setReportTitle(trimToNull(request.getReportTitle()));
        report.setReportSummary(trimToNull(request.getReportSummary()));
        report.setReportMarkdown(trimToNull(request.getReportMarkdown()));
        report.setWarningDate(request.getWarningDate());
        report.setSourceBatchNo(trimToNull(request.getSourceBatchNo()));
        // created_time 为 NOT NULL；请求未显式指定时按当前时刻填充
        report.setCreatedTime(request.getCreatedTime() != null ? request.getCreatedTime() : now);
        report.setUpdatedTime(request.getUpdatedTime());

        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException e) {
            log.warn("[riskPatrol] 报表新增命中唯一约束，uid：{}", uid, e);
            throw new CustomException(SystemErrorCodeEnum.CREATE_ERROR_DATA_EXITS, "bsg_news_patrol_report");
        }
        // MyBatis-Plus IdType.AUTO 在插入后回写自增主键
        Long reportId = report.getId();
        log.info("[riskPatrol] 报表行插入成功 reportId={} uid={}", reportId, uid);

        // 随报表携带的客户名单统一批量落 bsg_news_patrol_customers（多 VALUES，按 BATCH_SIZE 分片）
        List<NewsPatrolCustomerItem> customers = request.getCustomers();
        if (CollUtil.isNotEmpty(customers)) {
            saveCustomersInBatches(report, customers, now);
        }
        return uid;
    }

    /**
     * 客户明细统一批量落库入口：按 {@link #CUSTOMER_BATCH_SIZE} 切片分批处理。
     * <p>
     * 每批内执行三步：
     * <ol>
     *   <li>一次 IN 查快照宽表（cust_no 为主键，一对一）；</li>
     *   <li>校验 + 组装实体列表（null 项跳过、custNo 为空抛错回滚、快照缺失跳过计数）；</li>
     *   <li>一次多 VALUES 批量 INSERT；命中唯一约束则抛错回滚整批。</li>
     * </ol>
     * customers.size() ≤ 500 时恰好 1 批；&gt; 500 时多批。所有批次在同一事务内，
     * 任一批失败整体回滚，与改造前逐条 insert 的异常→回滚语义一致。
     */
    private void saveCustomersInBatches(BsgNewsPatrolReportEntity report,
                                        List<NewsPatrolCustomerItem> customers,
                                        LocalDateTime now) {
        Long reportId = report.getId();
        String uid = report.getUid();
        int totalInserted = 0;
        int totalSkipped = 0;

        for (int from = 0; from < customers.size(); from += CUSTOMER_BATCH_SIZE) {
            int to = Math.min(from + CUSTOMER_BATCH_SIZE, customers.size());
            List<NewsPatrolCustomerItem> chunk = customers.subList(from, to);

            // 阶段A：本批批量查快照（1 次 IN）
            Map<String, BsgNewsCustProfileSnapshotEntity> snapshotMap = batchLoadSnapshots(chunk);

            // 阶段B：校验 + 组装实体列表
            List<BsgNewsPatrolCustomersEntity> entities = new ArrayList<>(chunk.size());
            for (NewsPatrolCustomerItem item : chunk) {
                if (item == null) {
                    log.warn("[riskPatrol] 客户明细数组中存在 null 项，已跳过 reportId={}", reportId);
                    continue;
                }
                String custNo = StrUtil.trimToNull(item.getCustomerCode());
                // customerCode 为客户表 NOT NULL 字段来源，空值仍按原语义抛错回滚整批
                if (custNo == null) {
                    throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "customerCode");
                }
                BsgNewsCustProfileSnapshotEntity snapshot = snapshotMap.get(custNo);
                if (snapshot == null) {
                    // 快照宽表中无该客户：按业务规则不落 bsg_news_patrol_customers，仅打 warn 便于审计
                    log.warn("[riskPatrol] bsg_news_cust_profile_snapshot 中无客户号 {}，跳过落库 reportId={} uid={}",
                            custNo, reportId, uid);
                    totalSkipped++;
                    continue;
                }
                entities.add(buildCustomerEntity(report, item, snapshot, now));
            }

            // 阶段C：本批批量 INSERT（1 次多 VALUES）
            if (!entities.isEmpty()) {
                try {
                    customerMapper.batchInsert(entities);
                    totalInserted += entities.size();
                } catch (DuplicateKeyException e) {
                    log.warn("[riskPatrol] 客户明细批量插入命中唯一约束 uk_report_customer，reportId：{}",
                            reportId, e);
                    throw new CustomException(SystemErrorCodeEnum.CREATE_ERROR_DATA_EXITS, "bsg_news_patrol_customers");
                }
            }
        }

        log.info("[riskPatrol] 客户明细批量落库完成 reportId={} uid={} 请求条数={} 实际插入={} 快照缺失跳过={}",
                reportId, uid, customers.size(), totalInserted, totalSkipped);
    }

    /**
     * 批量加载客户画像快照，构建 custNo → snapshot 映射。
     * <p>
     * cust_no 是宽表主键，IN 查询结果天然一对一；去重后传入避免重复参数。
     */
    private Map<String, BsgNewsCustProfileSnapshotEntity> batchLoadSnapshots(List<NewsPatrolCustomerItem> customers) {
        Set<String> custNos = new HashSet<>();
        for (NewsPatrolCustomerItem item : customers) {
            if (item != null && StrUtil.isNotBlank(item.getCustomerCode())) {
                custNos.add(StrUtil.trim(item.getCustomerCode()));
            }
        }
        if (custNos.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BsgNewsCustProfileSnapshotEntity> rows =
                snapshotMapper.batchQueryByCustNos(new java.util.ArrayList<>(custNos));
        if (CollUtil.isEmpty(rows)) {
            return Collections.emptyMap();
        }
        return rows.stream()
                .filter(r -> r.getCustNo() != null)
                .collect(Collectors.toMap(BsgNewsCustProfileSnapshotEntity::getCustNo, Function.identity(),
                        (a, b) -> a));
    }

    /**
     * 构建单条客户实体：关联所属报表并冗余 uid/warningDate/sourceBatchNo，画像字段从 snapshot 补齐。
     * <p>
     * 纯内存构建，不含任何 DB 操作；DB 写入由 {@link #saveCustomersInBatches} 统一批量执行。
     * <p>
     * 调用方约定：{@code snapshot} 必非 null（快照缺失的客户应在调用前过滤跳过）。
     */
    private BsgNewsPatrolCustomersEntity buildCustomerEntity(BsgNewsPatrolReportEntity report,
                                                             NewsPatrolCustomerItem item,
                                                             BsgNewsCustProfileSnapshotEntity snapshot,
                                                             LocalDateTime now) {
        // 客户表 NOT NULL 字段：customer_code / warning_date
        String custNo = StrUtil.trimToNull(item.getCustomerCode());

        BsgNewsPatrolCustomersEntity customer = new BsgNewsPatrolCustomersEntity();
        // 关联所属报表
        customer.setReportId(report.getId());
        // 冗余自报表：整批客户与报表共用同一记录唯一标识
        customer.setUid(report.getUid());
        // 冗余自报表：智能体会话ID，整批客户共用
        customer.setSessionId(report.getSessionId());
        // 冗余自报表：预警日期、来源批次号
        customer.setWarningDate(report.getWarningDate());
        customer.setSourceBatchNo(report.getSourceBatchNo());

        customer.setCustomerCode(custNo);
        customer.setConductionType(trimToNull(item.getConductionType()));
        customer.setRelationDesc(trimAndLimit(item.getRelationDesc(), 255));
        customer.setConductionPath(trimAndLimit(item.getConductionPath(), 1000));

        // 画像字段从宽表补齐（调用方已保证 snapshot 非空）
        customer.setCustomerName(snapshot.getCustName());
        customer.setCustomerType(snapshot.getCustType());
        customer.setIndustryAgg(snapshot.getIndustryAgg());
        customer.setNodeName(snapshot.getNodeName());
        customer.setTeamName(snapshot.getTeamName());
        customer.setBusiType(snapshot.getBusiType());
        customer.setUsedAmt(snapshot.getUsedAmt());
        customer.setBizLine(snapshot.getBizLine());
        customer.setGuarMode(snapshot.getGuarMode());

        customer.setCreatedTime(now);
        customer.setUpdatedTime(null);
        return customer;
    }

    /** 查询排查名单并补齐余额展示值。 */
    @Override
    public PageDTO<BsgNewsPatrolCustomersEntity> pageCustomers(PageSearchDTO pageSearchDto) {
        // uid 必填：缺省会退化为全表扫描，前置校验拒绝
        if (pageSearchDto == null || pageSearchDto.getParams() == null
                || StrUtil.isBlank(MapUtil.getStr(pageSearchDto.getParams(), "uid"))) {
            log.warn("[riskPatrol] pageCustomers uid 为空，拒绝查询");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "uid");
        }
        String uid = StrUtil.trim(MapUtil.getStr(pageSearchDto.getParams(), "uid"));
        QueryWrapper<BsgNewsPatrolCustomersEntity> wrapper = new QueryWrapper<BsgNewsPatrolCustomersEntity>()
                .eq("uid", uid);
        applyCustomerSort(wrapper, pageSearchDto.getColumn(), pageSearchDto.getOrder());

        Page<BsgNewsPatrolCustomersEntity> page = customerMapper.selectPage(
                new Page<>(pageSearchDto.getCurrent(), pageSearchDto.getSize()), wrapper);
        log.info("[riskPatrol] pageCustomers SQL: {}", wrapper.getSqlSegment());
        PageDTO<BsgNewsPatrolCustomersEntity> pageDTO = PageDTO.<BsgNewsPatrolCustomersEntity>builder().build();
        BeanUtil.copyProperties(page, pageDTO, CommonConstant.RECORDS);
        pageDTO.setRecords(page.getRecords());
        // usedAmt 统一保留两位小数（HALF_UP），null 安全
        if (CollUtil.isNotEmpty(page.getRecords())) {
            page.getRecords().forEach(r -> {
                java.math.BigDecimal usedAmt = r.getUsedAmt() == null ? null
                        : r.getUsedAmt().setScale(2, RoundingMode.HALF_UP);
                r.setUsedAmt(usedAmt);
                // 固定两位小数展示字符串，toPlainString 避免科学计数法；null 保持 null
                r.setUsedAmtStr(usedAmt == null ? null : usedAmt.toPlainString());
            });
        }
        log.info("[riskPatrol] pageCustomers 查询完成 uid={} current={} size={} total={}",
                uid, pageSearchDto.getCurrent(), pageSearchDto.getSize(), pageDTO.getTotal());
        return pageDTO;
    }

    /**
     * 客户明细分页排序：仅允许白名单字段（conductionType/guarMode/usedAmt/id），用函数引用避免把用户输入拼成列名造成注入。
     * <p>
     * 排序优先级：
     * 1. 第一优先：按 column 参数指定的字段排序（用户指定的主排序）
     * 2. 第二优先：used_amt 降序（NULL 视为最小值排最后）
     * 3. 第三优先：id 升序兜底保证跨页稳定
     * <p>
     * 未指定 column 或非法时走默认排序：conduction_type 升序 -> used_amt 降序 -> id 升序
     * <p>
     * conductionType 特殊处理：使用 CASE WHEN 自定义业务顺序（直接→间接→传导）
     */
    private void applyCustomerSort(QueryWrapper<BsgNewsPatrolCustomersEntity> wrapper,
                                   String column, String order) {
        boolean desc = "desc".equalsIgnoreCase(StrUtil.trimToEmpty(order));

        // 特殊处理 conductionType：使用 CASE WHEN 自定义业务顺序
        if ("conductionType".equals(column) || "conduction_type".equals(column)) {
            // 自定义顺序：直接 (1) < 间接 (2) < 传导 (3) < 其他 (4)
            String caseSql = "CASE conduction_type " +
                              "WHEN '直接' THEN 1 " +
                              "WHEN '间接' THEN 2 " +
                              "WHEN '传导' THEN 3 " +
                              "ELSE 4 END";
            // 第一排序：传导类型自定义业务顺序
            if (desc) {
                wrapper.orderByDesc(caseSql);
            } else {
                wrapper.orderByAsc(caseSql);
            }
            // 第二排序：used_amt 降序（NULL 排最后）- CASE 升序确保 NULL 在后，used_amt 降序
            wrapper.orderBy(true, true, USED_AMT_NULL_SORT_SQL).orderByDesc("used_amt");
            // 第三排序：id 升序兜底
            wrapper.orderByAsc("id");
            return;
        }

        // 其他字段的常规处理
        String orderByColumn;
        switch (StrUtil.trimToEmpty(column)) {
            case "guarMode":
            case "guar_mode":
                orderByColumn = "guar_mode";
                break;
            case "usedAmt":
            case "used_amt":
                orderByColumn = "used_amt";
                break;
            case "id":
                orderByColumn = "id";
                break;
            default:
                // 默认排序：conduction_type 升序 -> used_amt 降序 -> id 升序兜底
                wrapper.orderByAsc("conduction_type")
                       .orderBy(true, true, USED_AMT_NULL_SORT_SQL).orderByDesc("used_amt")
                       .orderByAsc("id");
                return;
        }

        // 第一排序：指定列按用户方向排序
        if (desc) {
            wrapper.orderByDesc(orderByColumn);
        } else {
            wrapper.orderByAsc(orderByColumn);
        }
        // 第二排序：used_amt 降序（NULL 排最后）- CASE 升序确保 NULL 在后，used_amt 降序
        wrapper.orderBy(true, true, USED_AMT_NULL_SORT_SQL).orderByDesc("used_amt");
        // 第三排序：id 升序兜底
        wrapper.orderByAsc("id");
    }

    /** 按排查批次读取报表。 */
    @Override
    public List<BsgNewsPatrolReportEntity> listReportsByUid(String uid) {
        if (StrUtil.isBlank(uid)) {
            log.warn("[riskPatrol] listReportsByUid uid 为空，拒绝查询");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "uid");
        }
        LambdaQueryWrapper<BsgNewsPatrolReportEntity> wrapper = new LambdaQueryWrapper<BsgNewsPatrolReportEntity>()
                .eq(BsgNewsPatrolReportEntity::getUid, StrUtil.trim(uid))
                .orderByAsc(BsgNewsPatrolReportEntity::getId);
        List<BsgNewsPatrolReportEntity> list = reportMapper.selectList(wrapper);
        log.info("[riskPatrol] listReportsByUid 查询完成 uid={} hitCount={}", uid, list.size());
        return list;
    }

    /** 按会话查询并去重可下载的排查报告。 */
    @Override
    public List<NewsPatrolCustomerUidView> listPatrolCustomerUidsByConversation(String conversationId) {
        if (StrUtil.isBlank(conversationId)) {
            log.warn("[riskPatrol] listPatrolCustomerUidsByConversation conversationId 为空，拒绝查询");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "conversationId");
        }
        String trimmedId = StrUtil.trim(conversationId);
        List<PatrolCustomerUidTitleProjection> rows =
                chatMessageMapper.listPatrolCustomerUids(trimmedId);
        // 按 uid 去重并将原始长标题压缩为 ≤16 字短标题；fileType 统一输出默认 pdf
        java.util.LinkedHashMap<String, NewsPatrolCustomerUidView> deduped = new java.util.LinkedHashMap<>();
        for (PatrolCustomerUidTitleProjection row : rows) {
            if (deduped.containsKey(row.getUid())) {
                continue;
            }
            String compactTitle = titleGenerateService.generateCompactFileName(row.getTitle());
            String displayTitle = StrUtil.isNotBlank(compactTitle) ? compactTitle : row.getUid();
            deduped.put(row.getUid(),
                    new NewsPatrolCustomerUidView(row.getUid(), displayTitle,
                            NewsPatrolCustomerUidView.DEFAULT_FILE_TYPE));
        }
        List<NewsPatrolCustomerUidView> result = List.copyOf(deduped.values());
        log.info("[riskPatrol] listPatrolCustomerUidsByConversation 查询完成 conversationId={} hitCount={}",
                trimmedId, result.size());
        return result;
    }

    /** 通过名单批次定位任务标题。 */
    @Override
    public String findAgentSessionTitleByUid(String uid) {
        if (StrUtil.isBlank(uid)) {
            log.warn("[riskPatrol] findAgentSessionTitleByUid uid 为空，拒绝查询");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "uid");
        }
        String title = customerMapper.findAgentSessionTitleByUid(StrUtil.trim(uid));
        log.info("[riskPatrol] findAgentSessionTitleByUid 查询完成 uid={} titleHit={}", uid, StrUtil.isNotBlank(title));
        return title;
    }

    /** 通过名单批次定位任务会话。 */
    @Override
    public String findCustomerSessionIdByUid(String uid) {
        if (StrUtil.isBlank(uid)) {
            log.warn("[riskPatrol] findCustomerSessionIdByUid uid 为空，拒绝查询");
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "uid");
        }
        String sessionId = customerMapper.findSessionIdByUid(StrUtil.trim(uid));
        log.info("[riskPatrol] findCustomerSessionIdByUid 查询完成 uid={} sessionIdHit={}",
                uid, StrUtil.isNotBlank(sessionId));
        return sessionId;
    }

    /** 按 utf8mb4 字符数截断，避免切断增补区汉字的 UTF-16 代理对。 */
    private String trimAndLimit(String value, int limit) {
        String text = trimToNull(value);
        if (text == null || text.codePointCount(0, text.length()) <= limit) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, limit));
    }

    /** 去除首尾空白，空串转 null，避免把纯空白当作有效值落库。 */
    private String trimToNull(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        return StrUtil.trim(value);
    }
}
