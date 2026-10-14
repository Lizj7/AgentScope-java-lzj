package com.agentscope.platform.api;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.ApiRequestException;
import com.agentscope.platform.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.dto.SkillViews.SkillView;
import com.agentscope.platform.service.SkillBuilderCommandService;
import com.agentscope.platform.service.SkillPackageTransferService;
import com.agentscope.platform.service.SkillPackageTransferService.Download;

import jakarta.validation.Valid;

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

/** SkillPackageController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1")
@lombok.RequiredArgsConstructor
public class SkillPackageController {

    private final SkillBuilderCommandService commands;

    private final SkillPackageTransferService transfers;

    /** 处理 importPackage 对应的业务逻辑。 */
    @PostMapping(
            value = "/skill-builder/sessions/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderSessionView importPackage(@RequestParam("file") MultipartFile file)
            throws IOException {
        return commands.importPackage(file.getBytes());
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
                > com.agentscope.platform.skillbuilder.SkillResourceSupport.MAX_FILE_BYTES) {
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
