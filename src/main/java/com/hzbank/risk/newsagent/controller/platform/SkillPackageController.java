package com.hzbank.risk.newsagent.controller.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderSessionDTO;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillBuilderViews.SkillBuilderAssetView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
import com.hzbank.risk.newsagent.service.platform.SkillBuilderCommandService;
import com.hzbank.risk.newsagent.service.platform.SkillPackageTransferService;
import com.hzbank.risk.newsagent.service.platform.SkillPackageTransferService.Download;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * SkillPackageController 接口控制器，接收请求并委托业务服务。
 *
 * <p>负责 Skill 资源包（ZIP）的导入、单资产上传与打包下载等 HTTP 入口，自身不做业务校验，
 * 仅做参数透传并将文件字节交给 {@link SkillBuilderCommandService} 处理。
 */
@RestController
@RequestMapping("/api/v1")
@Slf4j
@lombok.RequiredArgsConstructor
public class SkillPackageController {

    private final SkillBuilderCommandService commands;

    private final SkillPackageTransferService transfers;

    /**
     * 导入 Skill 资源压缩包（ZIP），创建一个全新的草稿会话。
     *
     * <p>流程说明：
     * <ol>
     *   <li>以 multipart/form-data 接收名为 {@code file} 的 ZIP 包；</li>
     *   <li>{@link MultipartFile#getBytes()} 将整包读入内存字节数组（后续限额由解码层统一把关）；</li>
     *   <li>委托 {@link SkillBuilderCommandService#importPackage(byte[])} 完成解压、安全校验、
     *       SKILL.md 解析，并把每个资源以 SHA-256 内容寻址写入对象存储后落库。</li>
     * </ol>
     *
     * <p>成功返回 {@code 201 Created} 及新建会话视图；包非法/超限时由全局异常处理器映射为
     * {@code 422 Unprocessable Entity} 或 {@code 413 Payload Too Large}。
     *
     * @param file 前端上传的 skill.zip 包
     * @return 新建的 Builder 会话视图
     * @throws IOException 读取 multipart 文件流失败时抛出
     */
    @PostMapping(
            value = "/skill-builder/sessions/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderSessionDTO importPackage(@RequestParam("file") MultipartFile file)
            throws IOException {
        byte[] archive = file.getBytes();
        // 记录原始包体积与文件名，便于排查“解压炸弹/超限”类问题；不打印文件内容以避免泄露凭据或敏感数据
        log.info(
                "Import skill package requested, filename={}, sizeBytes={}",
                file.getOriginalFilename(),
                archive.length);
        SkillBuilderSessionDTO session = commands.importPackage(archive);
        log.info(
                "Import skill package succeeded, sessionId={}, assetCount={}",
                session.getId(),
                session.getAssets() == null ? 0 : session.getAssets().size());
        return session;
    }

    /** 处理 uploadAsset 对应的业务逻辑。 */
    @PostMapping(
            value = "/skill-builder/sessions/{sessionId}/assets",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderAssetView uploadAsset(
            @PathVariable String sessionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("resource_type") String resourceType,
            @RequestParam("relative_path") String relativePath)
            throws IOException {
        if (file.getSize()
                > com.hzbank.risk.newsagent.service.skillbuilder.SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(
                    HttpStatus.PAYLOAD_TOO_LARGE, ErrorMessages.ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT);
        }
        return commands.addBinaryAsset(
                sessionId, resourceType, relativePath, file.getBytes(), file.getContentType());
    }

    /** 处理 importVersion 对应的业务逻辑。 */
    @PostMapping(
            value = "/skills/{skillId}/versions/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillView importVersion(
            @PathVariable String skillId, @RequestParam("file") MultipartFile file)
            throws IOException {
        return commands.importVersion(skillId, file.getBytes());
    }

    /** 处理 publishAsVersion 对应的业务逻辑。 */
    @PostMapping("/skill-builder/sessions/{sessionId}/publish-version/{skillId}")
    public SkillView publishAsVersion(
            @PathVariable String sessionId,
            @PathVariable String skillId,
            @Valid @RequestBody SkillBuilderPublishRequest request) {
        return commands.publishAsVersion(sessionId, skillId, request);
    }

    /** 处理 builderPackage 对应的业务逻辑。 */
    @GetMapping("/skill-builder/sessions/{sessionId}/package.zip")
    public ResponseEntity<byte[]> builderPackage(@PathVariable String sessionId) {
        return response(transfers.builderPackage(sessionId));
    }

    /** 处理 builderAsset 对应的业务逻辑。 */
    @GetMapping("/skill-builder/sessions/{sessionId}/assets/{assetId}/download")
    public ResponseEntity<byte[]> builderAsset(
            @PathVariable String sessionId, @PathVariable String assetId) {
        return response(transfers.builderAsset(sessionId, assetId));
    }

    /** 处理 versionPackage 对应的业务逻辑。 */
    @GetMapping("/skills/{skillId}/versions/{versionId}/package.zip")
    public ResponseEntity<byte[]> versionPackage(
            @PathVariable String skillId, @PathVariable String versionId) {
        return response(transfers.versionPackage(skillId, versionId));
    }

    /** 处理 versionAsset 对应的业务逻辑。 */
    @GetMapping("/skills/{skillId}/versions/{versionId}/assets/{assetId}/download")
    public ResponseEntity<byte[]> versionAsset(
            @PathVariable String skillId,
            @PathVariable String versionId,
            @PathVariable String assetId) {
        return response(transfers.versionAsset(skillId, versionId, assetId));
    }

    /** 处理 response 对应的业务逻辑。 */
    private ResponseEntity<byte[]> response(Download file) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.filename(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(
                        "application/zip".equals(file.mediaType())
                                ? MediaType.parseMediaType("application/zip")
                                : MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(file.bytes().length)
                .body(file.bytes());
    }
}
