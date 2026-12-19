package com.hzbank.risk.newsagent.controller.ExternalCall;

import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.MailService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 邮件工具接口：PDF 及多附件报告邮件发送。
 * <p>
 * 本功能与 MCP 调用无关，属 utility 域（走 SSO 正常鉴权，不在免鉴权白名单内）。
 *
 * @author cbow
 */
@Tag(name = "工具类接口-邮件", description = "MailController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MailController {

    private final MailService mailService;
    private final OperBaseInfo operBaseInfo;

    /**
     * 发送报告邮件：支持多附件同封发送（兼容旧版单文件 {@code fileName} 入参）。
     * <p>
     * 发件人取当前登录操作员（OperBaseInfo.operNo），兼做工作区归属校验。
     * 业务异常在方法内捕获并转为 ResultObject.fail，不再依赖全局异常处理器。
     *
     * @param body 请求体，含 conversationId、sessionId、files/fileNames/fileName、receiverOperList 字段
     * @return 成功返回 success(true)；失败返回 fail(errorCode, message)
     */
    @Operation(summary = "发送报告邮件（支持多附件同封发送，兼容单文件fileName）")
    @PostMapping("/utility/mail/sendPdfReportMail")
    public ResultObject<Boolean> sendPdfReportMail(@RequestBody Map<String, Object> body) {
        String conversationId = asString(body == null ? null : body.get("conversationId"));
        String sessionId = asString(body == null ? null : body.get("sessionId"));
        List<MailService.ReportMailFile> mailFiles = parseMailFiles(body, sessionId);
        List<String> receiverOperList = parseReceiverOperList(body == null ? null : body.get("receiverOperList"));
        String sendOper = asString(body == null ? null : body.get("sendOper"));
        List<String> fileSummary = mailFiles.stream()
                .map(f -> StrUtil.blankToDefault(f.fileName(), f.target()))
                .toList();
        log.info("[Mail] sendPdfReportMail 收到请求 conversationId={} sessionId={} files={} receivers={}",
                conversationId, sessionId, fileSummary, receiverOperList);
        try {
            // OperBaseInfo 为 @RequestScope，仅在 web 请求线程内取值
            sendOper = StrUtil.isBlank(sendOper) ? operBaseInfo.getOperNo() : sendOper;
            mailService.sendPdfReportMail(sendOper, receiverOperList, conversationId, sessionId, mailFiles);
        } catch (CustomException e) {
            log.error("[Mail] sendPdfReportMail 业务异常 conversationId={} files={}: {}",
                    conversationId, fileSummary, e.getMessage());
            return ResultObject.fail(e.getErrorCode(), e.getErrorMessage());
        } catch (Exception e) {
            log.error("[Mail] sendPdfReportMail 系统异常 conversationId={} files={}",
                    conversationId, fileSummary, e);
            return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "邮件发送");
        }
        log.info("[Mail] sendPdfReportMail 处理完成 files={}", fileSummary);
        return ResultObject.success(Boolean.TRUE);
    }

    /** 解析待发送文件列表：按 files &gt; fileNames &gt; fileName 优先级组装。 */
    private List<MailService.ReportMailFile> parseMailFiles(Map<String, Object> body, String defaultSessionId) {
        if (body == null) {
            return List.of();
        }
        Object rawFiles = body.get("files");
        if (rawFiles instanceof List<?> list && !list.isEmpty()) {
            List<MailService.ReportMailFile> parsed = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String itemSessionId = StrUtil.blankToDefault(asString(map.get("sessionId")), defaultSessionId);
                    String itemFileName = asString(map.get("fileName"));
                    String itemTarget = asString(map.get("target"));
                    if (StrUtil.isNotBlank(itemTarget) || StrUtil.isNotBlank(itemFileName)) {
                        parsed.add(new MailService.ReportMailFile(itemSessionId, itemFileName, itemTarget));
                    }
                }
            }
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        Object rawFileNames = body.get("fileNames");
        if (rawFileNames instanceof List<?> list && !list.isEmpty()) {
            List<MailService.ReportMailFile> parsed = new ArrayList<>();
            for (Object item : list) {
                String name = asString(item);
                if (StrUtil.isNotBlank(name)) {
                    parsed.add(new MailService.ReportMailFile(defaultSessionId, name, null));
                }
            }
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        String fileName = asString(body.get("fileName"));
        if (StrUtil.isNotBlank(fileName)) {
            return List.of(new MailService.ReportMailFile(defaultSessionId, fileName, null));
        }
        return List.of();
    }

    /** 将对象安全转为 String，null 返回 null。 */
    private String asString(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }

    /** 解析 receiverOperList 入参：兼容 JSON 数组，元素统一转 String。 */
    @SuppressWarnings("unchecked")
    private List<String> parseReceiverOperList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return null;
        }
        return ((List<Object>) list).stream().map(String::valueOf).toList();
    }
}
