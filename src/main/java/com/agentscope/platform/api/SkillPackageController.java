package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderAssetView;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.application.SkillBuilderCommandService;
import com.agentscope.platform.application.SkillPackageTransferService;
import com.agentscope.platform.application.SkillPackageTransferService.Download;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class SkillPackageController {

    private final SkillBuilderCommandService commands;
    private final SkillPackageTransferService transfers;

    public SkillPackageController(SkillBuilderCommandService commands, SkillPackageTransferService transfers) {
        this.commands = commands;
        this.transfers = transfers;
    }

    @PostMapping(value = "/skill-builder/sessions/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderSessionView importPackage(@RequestParam("file") MultipartFile file) throws IOException {
        return commands.importPackage(file.getBytes());
    }

    @PostMapping(value = "/skill-builder/sessions/{sessionId}/assets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillBuilderAssetView uploadAsset(@PathVariable String sessionId, @RequestParam("file") MultipartFile file,
                                            @RequestParam("resource_type") String resourceType,
                                            @RequestParam("relative_path") String relativePath) throws IOException {
        if (file.getSize() > com.agentscope.platform.skillbuilder.SkillResourceSupport.MAX_FILE_BYTES) {
            throw new ApiRequestException(HttpStatus.PAYLOAD_TOO_LARGE, "Attachment exceeds the 20 MB limit");
        }
        return commands.addBinaryAsset(sessionId, resourceType, relativePath, file.getBytes(), file.getContentType());
    }

    @PostMapping(value = "/skills/{skillId}/versions/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillView importVersion(@PathVariable String skillId, @RequestParam("file") MultipartFile file)
            throws IOException {
        return commands.importVersion(skillId, file.getBytes());
    }

    @PostMapping("/skill-builder/sessions/{sessionId}/publish-version/{skillId}")
    public SkillView publishAsVersion(@PathVariable String sessionId, @PathVariable String skillId,
                                     @Valid @RequestBody SkillBuilderPublishRequest request) {
        return commands.publishAsVersion(sessionId, skillId, request);
    }

    @GetMapping("/skill-builder/sessions/{sessionId}/package.zip")
    public ResponseEntity<byte[]> builderPackage(@PathVariable String sessionId) {
        return response(transfers.builderPackage(sessionId));
    }

    @GetMapping("/skill-builder/sessions/{sessionId}/assets/{assetId}/download")
    public ResponseEntity<byte[]> builderAsset(@PathVariable String sessionId, @PathVariable String assetId) {
        return response(transfers.builderAsset(sessionId, assetId));
    }

    @GetMapping("/skills/{skillId}/versions/{versionId}/package.zip")
    public ResponseEntity<byte[]> versionPackage(@PathVariable String skillId, @PathVariable String versionId) {
        return response(transfers.versionPackage(skillId, versionId));
    }

    @GetMapping("/skills/{skillId}/versions/{versionId}/assets/{assetId}/download")
    public ResponseEntity<byte[]> versionAsset(@PathVariable String skillId, @PathVariable String versionId,
                                             @PathVariable String assetId) {
        return response(transfers.versionAsset(skillId, versionId, assetId));
    }

    private ResponseEntity<byte[]> response(Download file) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType("application/zip".equals(file.mediaType())
                        ? MediaType.parseMediaType("application/zip") : MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(file.bytes().length)
                .body(file.bytes());
    }
}
