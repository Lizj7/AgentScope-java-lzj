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

import java.util.List;
import java.util.Map;

/**
 * 邮件工具接口：PDF 报告邮件发送。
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
     * 发送 PDF 报告邮件：从子任务 output 目录读取 PDF 作为附件发送给收件人。
     * <p>
     * 发件人取当前登录操作员（OperBaseInfo.operNo），兼做工作区归属校验。
     * 业务异常在方法内捕获并转为 ResultObject.fail，不再依赖全局异常处理器。
     *
     * @param body 请求体，含 conversationId、sessionId、fileName、receiverOperList 字段
     * @return 成功返回 success(true)；失败返回 fail(errorCode, message)
     */
    @Operation(summary = "发送PDF报告邮件（子任务output目录PDF作为附件）")
    @PostMapping("/utility/mail/sendPdfReportMail")
    public ResultObject<Boolean> sendPdfReportMail(@RequestBody Map<String, Object> body) {
        String conversationId = body == null ? null : (String) body.get("conversationId");
        String sessionId = body == null ? null : (String) body.get("sessionId");
        String fileName = body == null ? null : (String) body.get("fileName");
        List<String> receiverOperList = parseReceiverOperList(body == null ? null : body.get("receiverOperList"));
        String sendOper = body == null ? null : (String) body.get("sendOper");
        log.info("[Mail] sendPdfReportMail 收到请求 conversationId={} sessionId={} fileName={} receivers={}",
                conversationId, sessionId, fileName, receiverOperList);
        try {
            // OperBaseInfo 为 @RequestScope，仅在 web 请求线程内取值
            sendOper = StrUtil.isBlank(sendOper) ? operBaseInfo.getOperNo() : sendOper;
            mailService.sendPdfReportMail(sendOper, receiverOperList, conversationId, sessionId, fileName);
        } catch (CustomException e) {
            log.error("[Mail] sendPdfReportMail 业务异常 conversationId={} fileName={}: {}",
                    conversationId, fileName, e.getMessage());
            return ResultObject.fail(e.getErrorCode(), e.getErrorMessage());
        } catch (Exception e) {
            log.error("[Mail] sendPdfReportMail 系统异常 conversationId={} fileName={}",
                    conversationId, fileName, e);
            return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "邮件发送");
        }
        log.info("[Mail] sendPdfReportMail 处理完成 fileName={}", fileName);
        return ResultObject.success(Boolean.TRUE);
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
