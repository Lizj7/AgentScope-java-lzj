package com.hzbank.risk.newsagent.controller.mcp;

import com.hzbank.risk.newsagent.util.MdcScope;
import com.hzbank.risk.newsagent.util.MdcUtils;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.tripartite.newspatrol.NewsPatrolCustomerUidView;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import com.hzbank.risk.newsagent.entity.platform.JngFileAssetEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.service.common.persistent.NewsPatrolService;
import com.hzbank.risk.newsagent.service.platform.PatrolPusherResolver;
import com.hzbank.risk.newsagent.service.platform.PatrolReportPdfService;
import com.hzbank.risk.newsagent.service.platform.TitleGenerateService;
import com.hzbank.risk.newsagent.util.AigcFileUploadUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 舆情排查名单 - 客户明细与报表查询控制器
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 * 供 risk-news-mcp 模块的 RiskCommonMcpServer 通过 HTTP 调用，
 * 将 bsg_news_patrol_customers / bsg_news_patrol_report 按 uid 检索能力暴露为 MCP tool 的数据源。
 *
 * @author cbow
 */
@Tag(name = "舆情排查-客户明细查询", description = "NewsPatrolCustomerQueryController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsPatrolCustomerQueryController {

    private final NewsPatrolService newsPatrolService;
    private final TitleGenerateService titleGenerateService;
    private final PatrolReportPdfService patrolReportPdfService;
    private final JngFileAssetMapper fileAssetMapper;
    private final PatrolPusherResolver pusherResolver;

    /**
     * 按 uid 分页查询排查名单客户明细。
     * <p>
     * 支持按 conduction_type / guar_mode / used_amt 排序（column 传 camelCase：conductionType/guarMode/usedAmt，
     * 兼容下划线写法）。未指定 column 或非法时走默认排序：conduction_type 升序、used_amt 降序、id 升序兜底。
     * 返回每条记录含 conductionType 字段。
     *
     * @param pageSearchDto 分页入参：current/size/column/order，params["uid"] 必填
     * @return 分页结果（实体字段 camelCase 输出）
     */
    @Operation(summary = "按uid分页查询舆情排查客户明细")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/listCustomers")
    public ResultObject<PageDTO<BsgNewsPatrolCustomersEntity>> listCustomers(
            @RequestBody PageSearchDTO pageSearchDto) {
        String uid = (pageSearchDto == null || pageSearchDto.getParams() == null)
                ? null : MapUtil.getStr(pageSearchDto.getParams(), "uid");
        log.info("[riskPatrol] listCustomers 收到分页请求 uid={} current={} size={} column={} order={}",
                uid,
                pageSearchDto == null ? null : pageSearchDto.getCurrent(),
                pageSearchDto == null ? null : pageSearchDto.getSize(),
                pageSearchDto == null ? null : pageSearchDto.getColumn(),
                pageSearchDto == null ? null : pageSearchDto.getOrder());
        PageDTO<BsgNewsPatrolCustomersEntity> page = newsPatrolService.pageCustomers(pageSearchDto);
        log.info("[riskPatrol] listCustomers 返回 uid={} total={} pages={}", uid, page.getTotal(), page.getPages());
        return ResultObject.success(page);
    }

    /**
     * 按 uid 查询舆情排查分析报表
     *
     * @param body 请求体，含 uid 字段
     * @return 匹配的报表列表（实体字段 camelCase 输出），无数据时为空列表
     */
    @Operation(summary = "按uid查询舆情排查分析报表")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/listReports")
    public ResultObject<List<BsgNewsPatrolReportEntity>> listReports(
            @RequestBody Map<String, String> body) {
        String uid = body == null ? null : body.get("uid");
        log.info("[riskPatrol] listReports 收到请求 uid={}", uid);
        List<BsgNewsPatrolReportEntity> list = newsPatrolService.listReportsByUid(uid);
        log.info("[riskPatrol] listReports 返回 uid={} hitCount={}", uid, list.size());
        return ResultObject.success(list);
    }

    /**
     * 按 uid 导出舆情排查完整 PDF 报告（含分析总结 + 排查客户名单表格），支持 PC 端与移动端两种形态。
     *
     * <p>优先复用 NAS 受控归档目录下已落盘的 {@code REPORT_PDF}；若历史记录尚未生成归档 PDF，
     * 则基于报表与客户明细实时渲染并返回。
     */
    @Operation(summary = "按uid导出舆情排查报告PDF（含分析总结与排查名单；type=1 移动端返回AIGC浏览地址）")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/exportCustomers")
    public Object exportCustomers(@RequestBody Map<String, String> body, HttpServletResponse response)
            throws IOException {
        String uid = body == null ? null : body.get("uid");
        int type = body == null ? 0 : parseType(body.get("type"));
        log.info("[riskPatrol] exportCustomers(PDF) 收到导出请求 uid={} type={}", uid, type);

        // 1. 生成紧凑合法文件名（≤ 16 字短标题 + _排查报告.pdf）
        String rawTitle = newsPatrolService.findAgentSessionTitleByUid(uid);
        String compactTitle = titleGenerateService.generateCompactFileName(rawTitle);
        String nameBase = StrUtil.isNotBlank(compactTitle) ? compactTitle : sanitizeFileName(uid);
        String fileName = nameBase + "_排查报告.pdf";

        // 2. 优先从 NAS 归档读取已生成的 PDF；未命中时实时渲染
        String sessionId = newsPatrolService.findCustomerSessionIdByUid(uid);
        try (MdcScope ignored = MdcScope.callback(null, sessionId, null)) {
            byte[] pdfBytes = loadArchivedPdfBytes(sessionId);
            if (pdfBytes == null || pdfBytes.length == 0) {
                List<BsgNewsPatrolReportEntity> reports = newsPatrolService.listReportsByUid(uid);
                BsgNewsPatrolReportEntity report = reports.isEmpty() ? null : reports.get(0);
                List<BsgNewsPatrolCustomersEntity> customers = loadAllCustomers(uid);
                // 空名单无法从明细反查会话，改用报表自身的会话 ID。
                if (StrUtil.isBlank(sessionId) && report != null) {
                    sessionId = report.getSessionId();
                    MdcScope.putId(MdcUtils.SESSION_ID, sessionId);
                }
                pdfBytes = patrolReportPdfService.renderFromEntities(
                        report, customers, nameBase + "排查报告", pusherResolver.resolveBySessionId(sessionId));
            }

            if (type == 1) {
                String url = AigcFileUploadUtils.upload(pdfBytes, fileName, sessionId);
                log.info("[riskPatrol] exportCustomers(PDF) 移动端上传完成 uid={} bytes={}",
                        uid, pdfBytes.length);
                return ResultObject.success(url);
            }

            String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
            response.setContentType("application/pdf");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setHeader("Content-Disposition", "attachment;filename=" + encodedName);
            response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
            response.setContentLength(pdfBytes.length);
            try (OutputStream outputStream = response.getOutputStream()) {
                outputStream.write(pdfBytes);
                outputStream.flush();
            }
            log.info("[riskPatrol] exportCustomers(PDF) PC端导出完成 uid={} fileName={} bytes={}",
                    uid, fileName, pdfBytes.length);
            return null;
        }
    }

    /** 尝试读取该会话已受控归档至 NAS 的 REPORT_PDF 文件字节流。 */
    private byte[] loadArchivedPdfBytes(String sessionId) {
        if (StrUtil.isBlank(sessionId)) {
            return null;
        }
        try {
            JngFileAssetEntity asset =
                    fileAssetMapper.selectOne(
                            new LambdaQueryWrapper<JngFileAssetEntity>()
                                    .eq(JngFileAssetEntity::getSessionId, sessionId)
                                    .eq(JngFileAssetEntity::getResourceType, "REPORT_PDF")
                                    .orderByDesc(JngFileAssetEntity::getCreatedAt)
                                    .last("LIMIT 1"));
            if (asset != null && StrUtil.isNotBlank(asset.getFileUrl())) {
                Path path = Path.of(asset.getFileUrl());
                if (Files.isRegularFile(path)) {
                    log.debug("[riskPatrol] 命中 NAS 归档 PDF: {}", path);
                    return Files.readAllBytes(path);
                }
            }
        } catch (Exception e) {
            log.warn("[riskPatrol] 读取 NAS 归档 PDF 失败，回退实时渲染 sessionId={}: {}", sessionId, e.getMessage());
        }
        return null;
    }

    /** 查询该 uid 对应的全部排查客户明细（最多 10000 条，按传导类型与用信额默认排序）。 */
    private List<BsgNewsPatrolCustomersEntity> loadAllCustomers(String uid) {
        PageSearchDTO pageSearchDto = new PageSearchDTO();
        pageSearchDto.setCurrent(1L);
        pageSearchDto.setSize(10000L);
        pageSearchDto.setParams(MapUtil.of("uid", uid));
        PageDTO<BsgNewsPatrolCustomersEntity> page = newsPatrolService.pageCustomers(pageSearchDto);
        return page.getRecords() == null ? List.of() : page.getRecords();
    }

    /**
     * 解析导出形态入参 type：兼容数字与字符串，null/空/非 "1" 一律视为 PC 端（0）。
     */
    private int parseType(String rawType) {
        if (StrUtil.isBlank(rawType)) {
            return 0;
        }
        try {
            int value = Integer.parseInt(rawType.trim());
            return value == 1 ? 1 : 0;
        } catch (NumberFormatException e) {
            log.warn("[riskPatrol] exportCustomers type 非法值 [{}]，按 PC 端处理", rawType);
            return 0;
        }
    }

    /**
     * 清洗文件名中的 Windows 非法字符（{@code \ / : * ? " < > |}），替换为下划线，
     * 防止下载时客户端命名失败。空串保持原样返回。
     */
    private String sanitizeFileName(String name) {
        if (StrUtil.isBlank(name)) {
            return name;
        }
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    /**
     * 按会话ID查询该会话下所有智能体任务排查报告的 uid、压缩短标题与文件类型集合（按 uid 去重）。
     * 返回条目默认携带 {@code fileType = "pdf"}。
     */
    @Operation(summary = "按会话ID查询排查报告uid、短标题与文件类型（默认 pdf）")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/listUidsByConversation")
    public ResultObject<List<NewsPatrolCustomerUidView>> listUidsByConversation(
            @RequestBody Map<String, String> body) {
        String conversationId = body == null ? null : body.get("conversationId");
        try (MdcScope ignored = MdcScope.callback(conversationId, null, null)) {
            log.info("[riskPatrol] listUidsByConversation 收到请求 conversationId={}", conversationId);
            List<NewsPatrolCustomerUidView> list =
                    newsPatrolService.listPatrolCustomerUidsByConversation(conversationId);
            log.info("[riskPatrol] listUidsByConversation 返回 conversationId={} hitCount={}",
                    conversationId, list.size());
            return ResultObject.success(list);
        }
    }

    /** 按 uid 获取压缩后的排查报告短标题（≤ 16 字）。 */
    @Operation(summary = "按uid获取舆情排查报告短标题")
    @PostMapping(value = "/whiteList/mcp/riskPatrol/getPatrolTitle")
    public ResultObject<String> getPatrolTitle(@RequestBody Map<String, String> body) {
        String uid = body == null ? null : body.get("uid");
        log.info("[riskPatrol] getPatrolTitle 收到请求 uid={}", uid);
        String rawTitle = newsPatrolService.findAgentSessionTitleByUid(uid);
        if (StrUtil.isBlank(rawTitle)) {
            log.info("[riskPatrol] getPatrolTitle 未查询到会话title uid={}", uid);
            return ResultObject.success(null);
        }
        String summary = titleGenerateService.generateCompactFileName(rawTitle);
        log.info("[riskPatrol] getPatrolTitle 返回 uid={} titleLen={} summaryLen={}",
                uid, rawTitle.length(), summary == null ? 0 : summary.length());
        return ResultObject.success(summary);
    }
}
