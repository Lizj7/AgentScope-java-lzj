package com.hzbank.risk.newsagent.controller.ExternalCall;

import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.ExternalCall.ImageParseService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * AIGC 图像识别工具接口。
 */
@Tag(name = "工具类接口-图像解析", description = "ImageParseController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class ImageParseController {

    private final ImageParseService imageParseService;
    private final OperBaseInfo operBaseInfo;

    @Operation(summary = "图像识别：上传图像并返回识别文本")
    @PostMapping("/utility/imageParse/recognize")
    public ResultObject<String> recognize(
            @Parameter(description = "图像文件", required = true)
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "会话id，可空")
            @RequestParam(value = "conversationId", required = false) String conversationId) {
        if (file == null || file.isEmpty()) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL);
        }
        try {
            byte[] imageBytes = file.getBytes();
            // OperBaseInfo 为 @RequestScope，仅在 web 请求线程内取值；先取好再传入 service，避免异步线程使用 request 作用域 bean
            String operNo = operBaseInfo.getOperNo();
            String nodeNo = operBaseInfo.getNodeNo();
            String result = imageParseService.recognize(imageBytes, file.getOriginalFilename(),
                    conversationId, operNo, nodeNo);
            return ResultObject.success(result);
        } catch (IOException e) {
            log.error("[ImageParse] 读取上传文件字节失败 fileName={}", file.getOriginalFilename(), e);
            return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, e.getMessage());
        }
    }
}
