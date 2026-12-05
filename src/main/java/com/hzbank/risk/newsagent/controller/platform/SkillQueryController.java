package com.hzbank.risk.newsagent.controller.platform;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillRequests.SkillVersionCreateRequest;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillVersionView;
import com.hzbank.risk.newsagent.dto.platform.SkillViews.SkillView;
// [LOCAL-DEV] 本地无行内 RoleService 远程鉴权服务，暂注释，回内网恢复
// import com.hzbank.risk.newsagent.service.common.persistent.RoleService;
import com.hzbank.risk.newsagent.service.platform.PlatformCommandService;
import com.hzbank.risk.newsagent.service.platform.PlatformQueryService;
import com.hzbank.risk.newsagent.service.platform.SkillDeletionService;
import com.hzbank.risk.newsagent.storage.ByteArrayMultipartFile;

import com.hzbank.risk.newsagent.util.ResultObject;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** SkillQueryController 接口控制器，接收请求并委托业务服务。 */
@RestController
@RequestMapping("/api/v1/skills")
@Slf4j
@lombok.RequiredArgsConstructor
public class SkillQueryController {

    private final PlatformQueryService queryService;

    private final PlatformCommandService commandService;

    private final SkillDeletionService deletions;

    // [LOCAL-DEV] 回内网恢复 RoleService 注入
    // private final RoleService roleService;

    /** 登录操作员上下文，用于在创建时获取当前操作员编号 operNo。 */
    private final OperBaseInfo operBaseInfo;

    @Value("${nas.read}")
    String readPath;

    /** 处理 listSkills 对应的业务逻辑。 */
    @GetMapping
    public List<SkillView> listSkills(@RequestParam(required = false) String roleNo) {
        String operNo = operBaseInfo.getOperNo();
        log.info("skill列表查询，操作员{} 入参:{}", operNo, roleNo);
        List<String> roleGroups;
        if (StrUtil.isBlank(roleNo)) {
            // [LOCAL-DEV] 本地未指定角色编号时返回全量 SKILL，回内网恢复按 RoleService 过滤
            // roleGroups = roleService.findAllRoleGroup(operNo);
            // if (CollUtil.isEmpty(roleGroups)) {
            //     throw new ApiRequestException(HttpStatus.FORBIDDEN, "当前操作员未分配任何角色分组");
            // }
            roleGroups = List.of();
        } else {
            // 显式传入角色编号时，直接以该角色编号作为查询条件
            roleGroups = CollUtil.newArrayList(roleNo);
        }
        return queryService.listSkills(roleGroups);
    }

    /** 读取当前对象的配置或业务属性。 */
    @GetMapping("/{skillId}")
    public SkillView getSkill(@PathVariable String skillId) {
        return queryService.getSkill(skillId);
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SkillView createSkill(@Valid @RequestBody SkillCreateRequest request) {
        // operNo 在 Controller 层从登录上下文获取，显式传入 Service
        String operNo = operBaseInfo.getOperNo();
        return commandService.createSkill(request, operNo);
    }

    /** 创建业务对象并返回处理结果。 */
    @PostMapping("/{skillId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillVersionView createVersion(
            @PathVariable String skillId, @Valid @RequestBody SkillVersionCreateRequest request) {
        return commandService.createSkillVersion(skillId, request);
    }

    /** 按业务约束删除目标资源。 */
    @DeleteMapping("/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable String skillId) {
        deletions.deleteSkill(skillId);
    }

    /** 按业务约束删除目标资源。 */
    @DeleteMapping("/{skillId}/versions/{versionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVersion(@PathVariable String skillId, @PathVariable String versionId) {
        deletions.deleteVersion(skillId, versionId);
    }

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "svg", "bmp", "webp");

    /**
     * 上传单张图片到默认存储目录，返回文件本地绝对路径。
     *
     * <p>文件名以 UUID 重命名并保留原始后缀；非图片扩展名直接拒绝。
     */
    @PostMapping("/uploadImage")
    @ResponseStatus(HttpStatus.CREATED)
    public ResultObject<String> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }

        String originalName = file.getOriginalFilename();
        String ext = originalName == null ? "" : FileUtil.extName(originalName).toLowerCase();
        if (!IMAGE_EXTENSIONS.contains(ext)) {
            throw new ApiRequestException(HttpStatus.BAD_REQUEST, "不支持的图片格式: " + ext);
        }

        // 文件名以 UUID 重命名并保留原始后缀，避免覆盖与路径穿越；统一落到 readPath/tmp 子目录
        String newName = UUID.randomUUID().toString() + "." + ext;
        Path dir = Paths.get(readPath, "tmp").toAbsolutePath().normalize();
        Files.createDirectories(dir);
        Path target = dir.resolve(newName);
        try {
            file.transferTo(target);
        } catch (IOException e) {
            log.error("图片写入失败: {}", target, e);
            throw new ApiRequestException(HttpStatus.INTERNAL_SERVER_ERROR, "图片写入失败");
        }

        log.info("图片上传成功: {}", target);
        return ResultObject.success(target.toString());
    }

    /**
     * 手机端上传单张图片（Base64）到默认存储目录，返回文件本地绝对路径。
     *
     * <p>接受 Base64 编码的图片数据（可含 {@code data:image/xxx;base64,} 前缀），
     * 解码后原样写入磁盘，不改变图片格式。
     * 文件名以 UUID 重命名并保留从 MIME 推断的后缀；非图片类型直接拒绝。
     */
    @PostMapping(value = "/uploadImagePhone", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResultObject<String> uploadImagePhone(
            @Valid @RequestBody SkillRequests.UploadImagePhoneRequest request) throws IOException {

        // 兼容客户端未带 ;base64, 前缀的情况，统一从请求体取原始值
        String fileBase64 = request.fileBase64();
        if (StrUtil.isBlank(fileBase64)) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }

        // 剥离可能存在的 data URL 前缀，如 "data:image/png;base64,"
        String base64Data = fileBase64;
        int prefixIdx = fileBase64.indexOf(";base64,");
        if (prefixIdx >= 0) {
            base64Data = fileBase64.substring(prefixIdx + ";base64,".length());
        } else if (fileBase64.startsWith("data:")) {
            // 兼容无 ;base64, 的 data URL（极少见）
            int commaIdx = fileBase64.indexOf(",");
            if (commaIdx > 0) {
                base64Data = fileBase64.substring(commaIdx + 1);
            }
        }

        byte[] imageData;
        try {
            imageData = Base64.getDecoder().decode(base64Data);
        } catch (IllegalArgumentException e) {
            throw new ApiRequestException(HttpStatus.BAD_REQUEST, "无效的 Base64 图片数据");
        }
        if (imageData.length == 0) {
            throw new ApiRequestException(HttpStatus.BAD_REQUEST, "图片数据为空");
        }

        // 根据文件头魔数判断真实图片格式，确保格式不变
        String ext = detectImageFormatByMagicBytes(imageData);
        if (ext == null) {
            throw new ApiRequestException(HttpStatus.BAD_REQUEST, "不支持的图片格式或无效图片数据");
        }

        // 文件名以 UUID 重命名并保留原始后缀，避免覆盖与路径穿越；统一落到 readPath/tmp 子目录
        String newName = UUID.randomUUID().toString() + "." + ext;
        Path dir = Paths.get(readPath, "tmp").toAbsolutePath().normalize();
        Files.createDirectories(dir);
        Path target = dir.resolve(newName);
        try {
            Files.write(target, imageData);
        } catch (IOException e) {
            log.error("图片写入失败: {}", target, e);
            throw new ApiRequestException(HttpStatus.INTERNAL_SERVER_ERROR, "图片写入失败");
        }

        log.info("手机上传图片保存成功: {}", target);
        return ResultObject.success(target.toAbsolutePath().toString());
    }

    /**
     * 根据文件头魔数检测图片真实格式，返回对应小写扩展名；无法识别时返回 null。
     * 仅做字节级匹配，不解码、不转码，保证图片格式不变。
     */
    private static String detectImageFormatByMagicBytes(byte[] data) {
        if (data.length < 4) {
            return null;
        }
        // PNG: 89 50 4E 47
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47) {
            return "png";
        }
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        // GIF: G I F
        if (data[0] == 0x47 && data[1] == 0x49 && data[2] == 0x46) {
            return "gif";
        }
        // BMP: B M
        if (data[0] == 0x42 && data[1] == 0x4D) {
            return "bmp";
        }
        // WebP: R I F F .... W E B P
        if (data.length >= 12
                && data[0] == 0x52 && data[1] == 0x49 && data[2] == 0x46 && data[3] == 0x46
                && data[8] == 0x57 && data[9] == 0x45 && data[10] == 0x42 && data[11] == 0x50) {
            return "webp";
        }
        // SVG: 以 "<?xml" 或 "<svg" 开头
        String head = new String(data, 0, Math.min(data.length, 32), StandardCharsets.UTF_8).trim().toLowerCase();
        if (head.startsWith("<?xml") || head.startsWith("<svg")) {
            return "svg";
        }
        return null;
    }

    /**
     * 按本地绝对路径读取文件并以 {@link MultipartFile} 形式返回（attachment 下载）。
     *
     * <p>与 {@code /previewFile} 相同的入参与校验逻辑，但响应为二进制附件，
     * 便于调用方直接以 {@code multipart/form-data} 二次转发或保存。
     */
    @GetMapping("/getFile")
    public ResponseEntity<MultipartFile> getFile(@RequestParam("path") String path) {
        ByteArrayMultipartFile wrapper = ByteArrayMultipartFile.loadFromPath(path);
        String fileName = wrapper.getOriginalFilename();
        MediaType mediaType = MediaType.parseMediaType(wrapper.getContentType());
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(encodedName, StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");

        return ResponseEntity.ok().headers(headers).body(wrapper);
    }

    /**
     * 根据本地文件路径流式返回文件内容，用于前端预览。
     *
     * <p>仅接受本地绝对路径；浏览器可直接通过 {@code <a href="..." target="_blank">}
     * 或 {@code <iframe>} 打开。响应头包含：
     * <ul>
     *   <li>{@code Content-Type}：真实 MIME（如 image/png、application/pdf）</li>
     *   <li>{@code Content-Disposition: inline; filename=...}：内联预览 + 建议文件名</li>
     * </ul>
     *
     * <p>图片类型文件先读取为 byte[] 再编码为 Base64 写入 JSON 响应体，
     * 前端可直接用 {@code dataUrl} 字段渲染。
     */
    @GetMapping("/previewFile")
    public ResponseEntity<?> previewFile(@RequestParam("path") String path) {
        if (StrUtil.isBlank(path)) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }

        File file = new File(path);
        if (!file.exists() || !file.isFile()) {
            throw new ResourceNotFoundException(ErrorMessages.RESOURCE_NOT_FOUND);
        }

        String fileName = file.getName();
        String ext = FileUtil.extName(fileName).toLowerCase();

        // 图片类型：读入内存 → Base64 → JSON 返回
        if (IMAGE_EXTENSIONS.contains(ext)) {
            try {
                byte[] bytes = Files.readAllBytes(file.toPath());
                String base64 = Base64.getEncoder().encodeToString(bytes);
                String mimeType = resolveMediaType(ext).toString();
                String dataUrl = "data:" + mimeType + ";base64," + base64;
                return ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of(
                                "fileName", fileName,
                                "mediaType", mimeType,
                                "base64", base64,
                                "dataUrl", dataUrl));
            } catch (IOException e) {
                log.error("读取图片文件失败: {}", path, e);
                throw new ApiRequestException(HttpStatus.INTERNAL_SERVER_ERROR, "读取文件失败");
            }
        }

        // 非图片类型：保持原有流式返回
        MediaType mediaType = resolveMediaType(ext);
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(
                ContentDisposition.inline().filename(encodedName, StandardCharsets.UTF_8).build());
        // 禁止浏览器嗅探 Content-Type，防止 XSS
        headers.set("X-Content-Type-Options", "nosniff");

        return ResponseEntity.ok().headers(headers).body(new FileSystemResource(file));
    }

    /** 根据扩展名推断完整 MIME 类型，未匹配时回退 application/octet-stream。 */
    private static MediaType resolveMediaType(String ext) {
        return switch (ext) {
            case "md" -> MediaType.parseMediaType("text/markdown");
            case "txt" -> MediaType.TEXT_PLAIN;
            case "json" -> MediaType.APPLICATION_JSON;
            case "java", "kt", "scala" -> MediaType.parseMediaType("text/x-java");
            case "xml" -> MediaType.APPLICATION_XML;
            case "html", "htm" -> MediaType.TEXT_HTML;
            case "css" -> MediaType.parseMediaType("text/css");
            case "js" -> MediaType.parseMediaType("application/javascript");
            case "csv" -> MediaType.parseMediaType("text/csv");
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "svg" -> MediaType.parseMediaType("image/svg+xml");
            case "bmp" -> MediaType.parseMediaType("image/bmp");
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "yaml", "yml" -> MediaType.parseMediaType("application/yaml");
            case "py" -> MediaType.parseMediaType("text/x-python");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
