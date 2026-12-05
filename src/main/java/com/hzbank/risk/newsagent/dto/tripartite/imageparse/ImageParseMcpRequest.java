package com.hzbank.risk.newsagent.dto.tripartite.imageparse;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP 图像识别请求参数
 * <p>
 * 接口：/whiteList/mcp/imageParse/recognize
 * 入参为 Base64 编码的图片数据（可含 data:image/xxx;base64, 前缀）与会话 ID，
 * 由服务端解码后调用 ImageParseService 完成 AIGC 图像识别。
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "ImageParseMcpRequest", description = "MCP图像识别请求参数")
public class ImageParseMcpRequest {

    /**
     * Base64 编码的图片数据（可含 {@code data:image/xxx;base64,} 前缀）
     */
    @NotBlank(message = "fileBase64不能为空")
    @Schema(description = "Base64编码的图片数据，可含data:image/xxx;base64,前缀", requiredMode = Schema.RequiredMode.REQUIRED)
    private String fileBase64;

    /**
     * 智能体会话ID（当前 agent session），用于调用留痕溯源；可空
     */
    @Schema(description = "智能体会话ID(agent session)，用于溯源；可空")
    private String sessionId;
}
