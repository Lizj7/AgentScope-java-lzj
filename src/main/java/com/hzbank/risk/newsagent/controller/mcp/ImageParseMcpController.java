package com.hzbank.risk.newsagent.controller.mcp;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.McpToolInvoke;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.tripartite.imageparse.ImageParseMcpRequest;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Base64;
import java.util.UUID;

/**
 * AIGC 图像识别 MCP 工具接口。
 * <p>
 * /mcp/** 路径被 AuthJetInterceptor 排除（免入站鉴权）。
 * 入参为 Base64 编码的图片数据与会话 ID，由服务端解码后调用 ImageParseService 完成识别。
 *
 * @author cbow
 */
@Tag(name = "工具类接口-图像识别(MCP)", description = "ImageParseMcpController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ImageParseMcpController {

    private final ImageParseService imageParseService;
    private final OperBaseInfo operBaseInfo;

    @Operation(summary = "MCP图像识别：Base64图片解码后执行AIGC识别，返回识别文本")
    @PostMapping("/whiteList/mcp/imageParse/recognize")
    @McpToolInvoke
    public ResultObject<String> recognize(@Valid @RequestBody ImageParseMcpRequest request) {
        // 防御性判空：@Valid 依赖 Spring Validation 配置，此处显式判空兜底
        if (request == null || StrUtil.isBlank(request.getFileBase64())) {
            return ResultObject.fail(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("[ImageParseMcp] 收到请求 sessionId={}", request.getSessionId());

        // 1. 参考 SkillQueryController.uploadImagePhone：剥离 data URL 前缀后 Base64 解码
        byte[] imageData = decodeBase64Image(request.getFileBase64());
        if (imageData == null) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL);
        }

        // 2. 生成文件名：UUID + .png（扩展名仅用于日志展示，AIGC 上传按字节流处理）
        String fileName = UUID.randomUUID().toString() + ".png";

        // 3. MCP 白名单路径免入站鉴权，AuthJetInterceptor 不执行 login()，operNo 为 null。
        //    getOperNo() 直接返回 null（无副作用）；getNodeNo() 内部触发 findOperByOperNo(null)，
        //    OperServiceImpl 对 blank operNo 直接返回 null，不会抛异常。
        //    try-catch 兜底防止极端情况下 Feign fallback 抛异常导致接口不可用。
        String operNo;
        String nodeNo;
        try {
            operNo = operBaseInfo.getOperNo();
            nodeNo = operBaseInfo.getNodeNo();
        } catch (Exception e) {
            log.warn("[ImageParseMcp] 获取操作员信息失败，operNo/nodeNo 置空 sessionId={}", request.getSessionId(), e);
            operNo = null;
            nodeNo = null;
        }

        // 4. 参考 ImageParseServiceImpl.recognizeWithLogId：调用 service 完成 上传→获取会话→识别
        String result = imageParseService.recognize(imageData, fileName, request.getSessionId(), operNo, nodeNo);
        log.info("[ImageParseMcp] 识别完成 sessionId={} resultLength={}",
                request.getSessionId(), result == null ? 0 : result.length());

        return ResultObject.success(result);
    }

    /**
     * 参考 SkillQueryController.uploadImagePhone：剥离可能的 data URL 前缀后 Base64 解码。
     *
     * @param fileBase64 原始 Base64 字符串（可含 {@code data:image/xxx;base64,} 前缀）
     * @return 解码后的图片字节数组；入参非法或解码失败时返回 null
     */
    private static byte[] decodeBase64Image(String fileBase64) {
        String base64Data = fileBase64;
        int prefixIdx = fileBase64.indexOf(";base64,");
        if (prefixIdx >= 0) {
            base64Data = fileBase64.substring(prefixIdx + ";base64,".length());
        } else if (fileBase64.startsWith("data:")) {
            int commaIdx = fileBase64.indexOf(",");
            if (commaIdx > 0) {
                base64Data = fileBase64.substring(commaIdx + 1);
            }
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(base64Data);
            return decoded.length == 0 ? null : decoded;
        } catch (IllegalArgumentException e) {
            log.error("[ImageParseMcp] 无效的 Base64 图片数据", e);
            return null;
        }
    }
}
