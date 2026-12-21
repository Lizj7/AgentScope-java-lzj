package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngFileAssetEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import com.hzbank.risk.newsagent.storage.NasTextWriter;
import com.hzbank.risk.newsagent.util.IdGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 主智能体路径受限工作区文件服务（宿主机零冷启动，严格锁定 {@code <operNo>/<conversationId>}）。
 *
 * <p>权限边界设计：
 * <ul>
 *   <li><b>子智能体归档产物 & 任务 output/：严格只读</b>（保护历史报告与排查底稿不被篡改，支持 PDFBox 自动提取 PDF 文本）；</li>
 *   <li><b>主智能体工作目录 {@code workspaces/<operNo>/<conversationId>/supervisor/}：可读可写可编辑</b>，
 *       用于跨任务汇总、撰写/修改对比报告，并自动镜像登记到 {@code jng_task_artifact} 与 {@code jng_file_asset} 供前端预览下载。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupervisorWorkspaceService {

    private static final int DEFAULT_READ_LINE_LIMIT = 200;
    private static final int MAX_READ_LINE_LIMIT = 400;
    private static final long MAX_WRITE_BYTES = 5L * 1024 * 1024;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SupervisorTaskRepository supervisorTaskRepository;
    private final JngFileAssetMapper fileAssetMapper;
    private final NasTextWriter nasTextWriter;

    @Value("${nas.readWirte}")
    private String workspaceRoot;

    @Value("${nas.read}")
    private String archiveRoot;

    /** 列出当前对话下主智能体可访问的全部文件（主目录可写文件 + 子任务受控归档产物 + 任务 output 只读文件）。 */
    public Map<String, Object> listWorkspaceFiles(String operNo, String conversationId) {
        List<Map<String, Object>> supervisorFiles = new ArrayList<>();
        Path supRoot = resolveSupervisorRoot(operNo, conversationId);
        if (Files.isDirectory(supRoot)) {
            try (Stream<Path> walk = Files.walk(supRoot, 3)) {
                walk.filter(Files::isRegularFile)
                        .sorted(Comparator.comparing(Path::toString))
                        .forEach(
                                p -> {
                                    String rel = supRoot.relativize(p).toString().replace('\\', '/');
                                    Map<String, Object> item = new LinkedHashMap<>();
                                    item.put("path", "supervisor/" + rel);
                                    item.put("file_name", p.getFileName().toString());
                                    item.put("writable", true);
                                    item.put("size_bytes", safeSize(p));
                                    item.put("updated_at", safeLastModified(p));
                                    supervisorFiles.add(item);
                                });
            } catch (IOException e) {
                log.warn("[SUPERVISOR-FS] 遍历主智能体目录失败: {}", supRoot, e);
            }
        }

        List<Map<String, Object>> artifacts = new ArrayList<>();
        for (JngTaskArtifactEntity art : supervisorTaskRepository.listArtifactsByConversation(conversationId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("artifact_id", art.getId());
            item.put("read_target", "artifact:" + art.getId());
            item.put("task_session_id", art.getTaskSessionId());
            item.put("artifact_type", art.getArtifactType());
            item.put("file_name", art.getFileName());
            item.put("media_type", art.getMediaType());
            item.put("size_bytes", art.getSizeBytes());
            item.put("writable", false);
            item.put("summary", truncate(art.getSummaryText(), 180));
            item.put("created_at", art.getCreatedAt() == null ? null : TS.format(art.getCreatedAt()));
            artifacts.add(item);
        }

        List<Map<String, Object>> taskOutputFiles = new ArrayList<>();
        Path tasksRoot = resolveConversationTasksRoot(operNo, conversationId);
        if (Files.isDirectory(tasksRoot)) {
            for (JngAgentSessionEntity session : supervisorTaskRepository.listSessionsByConversation(conversationId)) {
                if (!RecordStatus.SUCCEEDED.equals(session.getStatus())) {
                    continue;
                }
                Path outputDir = tasksRoot.resolve(sanitizeSegment(session.getId())).resolve("output").normalize();
                if (!outputDir.startsWith(tasksRoot) || !Files.isDirectory(outputDir)) {
                    continue;
                }
                try (Stream<Path> list = Files.list(outputDir)) {
                    list.filter(Files::isRegularFile)
                            .sorted(Comparator.comparing(Path::toString))
                            .forEach(
                                    p -> {
                                        String fname = p.getFileName().toString();
                                        Map<String, Object> item = new LinkedHashMap<>();
                                        item.put("path", "tasks/" + session.getId() + "/output/" + fname);
                                        item.put("task_session_id", session.getId());
                                        item.put("file_name", fname);
                                        item.put("writable", false);
                                        item.put("size_bytes", safeSize(p));
                                        taskOutputFiles.add(item);
                                    });
                } catch (IOException e) {
                    log.debug("[SUPERVISOR-FS] 读取任务输出目录失败: {}", outputDir, e);
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conversation_id", conversationId);
        result.put("supervisor_files", supervisorFiles);
        result.put("archived_artifacts", artifacts);
        result.put("task_output_files", taskOutputFiles);
        result.put(
                "note",
                "supervisor/ 下文件可读写编辑；archived_artifacts 与 tasks/*/output/ 仅只读，"
                        + "支持 .md/.txt/.json/.csv、.pdf 及 .xlsx 文本提取。");
        return result;
    }

    /**
     * 按路径或产物 ID 分页读取文本或 PDF 提取文本（强制归属与路径穿越校验）。
     *
     * @param target 支持 {@code artifact:<artifactId>}、{@code art-...}、{@code supervisor/<rel>}、
     *               {@code tasks/<sessionId>/output/<file>}
     */
    public Map<String, Object> readWorkspaceFile(
            String operNo, String conversationId, String target, Integer startLine, Integer lineLimit) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("target 不能为空，请先调用 workspace_list_files 获取可读路径或 artifact_id。");
        }
        ResolvedReadTarget resolved = resolveReadablePath(operNo, conversationId, target.trim());
        if (!Files.isRegularFile(resolved.path())) {
            throw new IllegalArgumentException("目标文件不存在: " + target);
        }

        String fullText = extractReadableText(resolved.path());
        List<String> lines = fullText.lines().toList();
        int totalLines = lines.size();
        int start = Math.max(1, startLine == null ? 1 : startLine);
        int limit =
                lineLimit == null || lineLimit <= 0
                        ? DEFAULT_READ_LINE_LIMIT
                        : Math.min(lineLimit, MAX_READ_LINE_LIMIT);
        int fromIdx = Math.min(start - 1, totalLines);
        int toIdx = Math.min(fromIdx + limit, totalLines);

        StringBuilder content = new StringBuilder();
        for (int i = fromIdx; i < toIdx; i++) {
            content.append(i + 1).append(": ").append(lines.get(i)).append('\n');
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("target", target);
        result.put("file_name", resolved.fileName());
        result.put("writable", resolved.writable());
        result.put("start_line", totalLines == 0 ? 0 : fromIdx + 1);
        result.put("end_line", toIdx);
        result.put("total_lines", totalLines);
        result.put("has_more", toIdx < totalLines);
        result.put("content", content.toString());
        return result;
    }

    /**
     * 解析并读取工作区内文件的原始字节（供外部服务如邮件附件使用）。
     * <p>
     * 执行与 {@link #readWorkspaceFile} 相同的归属校验与路径越狱拦截。
     *
     * @param operNo         操作员号（归属校验）
     * @param conversationId 会话ID
     * @param target         可读路径（artifact:/supervisor//tasks/sessionId/output/file）
     * @return 文件字节内容
     * @throws IllegalArgumentException 目标文件不存在时抛出
     * @throws SecurityException        路径越界时抛出
     */
    public byte[] readFileBytes(String operNo, String conversationId, String target) {
        ResolvedReadTarget resolved = resolveReadablePath(operNo, conversationId, target.trim());
        if (!Files.isRegularFile(resolved.path())) {
            throw new IllegalArgumentException("目标文件不存在: " + target);
        }
        try {
            return Files.readAllBytes(resolved.path());
        } catch (IOException e) {
            throw new IllegalStateException("读取文件失败: " + resolved.path(), e);
        }
    }

    /**
     * 按受控路径解析并读取工作区文件字节（供前端下载接口使用），额外返回文件名。
     * <p>
     * 执行与 {@link #readFileBytes} 相同的归属校验与路径越狱拦截；
     * 文件不存在时抛 {@link IllegalArgumentException}，路径越界时抛 {@link SecurityException}（由全局异常处理器统一兜底）。
     *
     * @param operNo         操作员号（归属校验）
     * @param conversationId 会话ID
     * @param target         可读路径（artifact:/supervisor//tasks/sessionId/output/file）
     * @return 文件名 + 文件字节内容
     */
    public WorkspaceFileDownload downloadFile(String operNo, String conversationId, String target) {
        ResolvedReadTarget resolved = resolveReadablePath(operNo, conversationId, target.trim());
        if (!Files.isRegularFile(resolved.path())) {
            throw new IllegalArgumentException("目标文件不存在: " + target);
        }
        try {
            return new WorkspaceFileDownload(resolved.fileName(), Files.readAllBytes(resolved.path()));
        } catch (IOException e) {
            throw new IllegalStateException("读取文件失败: " + resolved.path(), e);
        }
    }

    /**
     * 在主智能体专属目录 {@code supervisor/} 下新建或覆盖写入文档，并镜像登记至归档产物表供前端下载。
     */
    public Map<String, Object> writeSupervisorFile(
            String operNo, String conversationId, String relativePath, String content) {
        Path target = resolveSupervisorWritablePath(operNo, conversationId, relativePath);
        String safeContent = content == null ? "" : content;
        byte[] bytes = safeContent.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_WRITE_BYTES) {
            throw new IllegalArgumentException("写入内容超出单文件上限（5MB）");
        }
        try {
            nasTextWriter.writeAtomic(target, safeContent);
        } catch (Exception e) {
            throw new IllegalStateException("写入主智能体工作区文件失败: " + e.getMessage(), e);
        }
        String normalizedRel =
                resolveSupervisorRoot(operNo, conversationId).relativize(target).toString().replace('\\', '/');
        String artifactId = mirrorSupervisorDocToArchive(
                operNo, conversationId, target.getFileName().toString(), normalizedRel, bytes, safeContent);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", "supervisor/" + normalizedRel);
        result.put("artifact_id", artifactId);
        result.put("size_bytes", bytes.length);
        result.put("line_count", safeContent.lines().count());
        result.put("status", "written");
        return result;
    }

    /**
     * 对主智能体专属目录 {@code supervisor/} 下的已有文档执行精确文本替换（防止误覆盖全文）。
     */
    public Map<String, Object> editSupervisorFile(
            String operNo, String conversationId, String relativePath, String oldText, String newText) {
        if (oldText == null || oldText.isEmpty()) {
            throw new IllegalArgumentException("old_text 不能为空；如需新建或全量覆盖文件，请使用 workspace_write_file。");
        }
        Path target = resolveSupervisorWritablePath(operNo, conversationId, relativePath);
        if (!Files.isRegularFile(target)) {
            throw new IllegalArgumentException(
                    "待编辑文件不存在: supervisor/" + relativePath + "，请先确认路径或使用 workspace_write_file 创建。");
        }
        String existing;
        try {
            existing = Files.readString(target, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取待编辑文件失败: " + e.getMessage(), e);
        }
        int occurrences = countOccurrences(existing, oldText);
        if (occurrences == 0) {
            throw new IllegalArgumentException("未在文件中找到完全匹配的 old_text，请先使用 workspace_read_file 核对原文后再编辑。");
        }
        if (occurrences > 1) {
            throw new IllegalArgumentException(
                    "old_text 在文件中出现 " + occurrences + " 次，请补充更多上下文行以唯一锁定替换位置。");
        }
        String replacement = newText == null ? "" : newText;
        String updated = existing.replace(oldText, replacement);
        byte[] bytes = updated.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_WRITE_BYTES) {
            throw new IllegalArgumentException("编辑后文件超出上限（5MB）");
        }
        try {
            nasTextWriter.writeAtomic(target, updated);
        } catch (Exception e) {
            throw new IllegalStateException("保存编辑后的文件失败: " + e.getMessage(), e);
        }
        String normalizedRel =
                resolveSupervisorRoot(operNo, conversationId).relativize(target).toString().replace('\\', '/');
        String artifactId = mirrorSupervisorDocToArchive(
                operNo, conversationId, target.getFileName().toString(), normalizedRel, bytes, updated);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", "supervisor/" + normalizedRel);
        result.put("artifact_id", artifactId);
        result.put("size_bytes", bytes.length);
        result.put("line_count", updated.lines().count());
        result.put("status", "edited");
        return result;
    }

    /** 解析受控归档产物的宿主机物理文件（带归属校验，供前端下载或在线预览接口使用）。 */
    public Optional<ResolvedArtifactDownload> resolveArtifactForDownload(
            String artifactId, String conversationId, String operNo) {
        Optional<JngTaskArtifactEntity> owned =
                supervisorTaskRepository.findOwnedArtifact(artifactId, conversationId, operNo);
        if (owned.isEmpty()) {
            return Optional.empty();
        }
        JngTaskArtifactEntity art = owned.get();
        Path archiveBase = Path.of(archiveRoot).toAbsolutePath().normalize();
        Path physical = archiveBase.resolve(art.getArchiveRelPath()).normalize();
        if (!physical.startsWith(archiveBase) || !Files.isRegularFile(physical)) {
            return Optional.empty();
        }
        return Optional.of(new ResolvedArtifactDownload(art, physical));
    }

    /**
     * 汇总当前对话工作区下的全部可预览产物（统一合并 NAS 任务 {@code output/} 目录、主智能体 {@code supervisor/} 目录与受控归档索引并按文件去重）。
     */
    public List<WorkspaceFileItem> listUnifiedWorkspaceFiles(String operNo, String conversationId) {
        Map<String, WorkspaceFileItem> dedup = new LinkedHashMap<>();

        // 1. 优先扫描各子任务 NAS output/ 目录下的真实产物文件
        Path tasksRoot = resolveConversationTasksRoot(operNo, conversationId);
        if (Files.isDirectory(tasksRoot)) {
            for (JngAgentSessionEntity session :
                    supervisorTaskRepository.listSessionsByConversation(conversationId)) {
                if (!RecordStatus.SUCCEEDED.equals(session.getStatus())) {
                    continue;
                }
                Path outputDir =
                        tasksRoot.resolve(sanitizeSegment(session.getId())).resolve("output").normalize();
                if (!outputDir.startsWith(tasksRoot) || !Files.isDirectory(outputDir)) {
                    continue;
                }
                try (Stream<Path> list = Files.list(outputDir)) {
                    list.filter(Files::isRegularFile)
                            .sorted(Comparator.comparing(Path::toString))
                            .forEach(
                                    p -> {
                                        String fname = p.getFileName().toString();
                                        String key = session.getId() + "::" + fname;
                                        dedup.put(
                                                key,
                                                new WorkspaceFileItem(
                                                        "tasks/" + session.getId() + "/output/" + fname,
                                                        session.getId(),
                                                        fname,
                                                        guessMediaType(fname),
                                                        safeSize(p),
                                                        classifyOutputCategory(fname),
                                                        safeLastModified(p)));
                                    });
                } catch (IOException e) {
                    log.debug("[SUPERVISOR-FS] 扫描任务 output 目录失败: {}", outputDir, e);
                }
            }
        }

        // 2. 扫描主智能体 supervisor/ 目录下的汇总/修订文档
        Path supRoot = resolveSupervisorRoot(operNo, conversationId);
        if (Files.isDirectory(supRoot)) {
            try (Stream<Path> walk = Files.walk(supRoot, 3)) {
                walk.filter(Files::isRegularFile)
                        .sorted(Comparator.comparing(Path::toString))
                        .forEach(
                                p -> {
                                    String rel = supRoot.relativize(p).toString().replace('\\', '/');
                                    String fname = p.getFileName().toString();
                                    String key = "supervisor::" + fname;
                                    dedup.put(
                                            key,
                                            new WorkspaceFileItem(
                                                    "supervisor/" + rel,
                                                    "supervisor",
                                                    fname,
                                                    guessMediaType(fname),
                                                    safeSize(p),
                                                    "SUPERVISOR_DOC",
                                                    safeLastModified(p)));
                                });
            } catch (IOException e) {
                log.debug("[SUPERVISOR-FS] 扫描 supervisor 目录失败: {}", supRoot, e);
            }
        }

        // 3. 补齐仅存于受控归档索引中的历史产物（去重，不覆盖已有 output/ 或 supervisor/ 条目）
        // 索引按创建时间升序返回。工作区文件缺失时，同名文件选最近一次归档。
        List<JngTaskArtifactEntity> archived = supervisorTaskRepository.listArtifactsByConversation(conversationId);
        for (int index = archived.size() - 1; index >= 0; index--) {
            JngTaskArtifactEntity art = archived.get(index);
            String sid = art.getTaskSessionId() == null ? "supervisor" : art.getTaskSessionId();
            String key = sid + "::" + art.getFileName();
            dedup.putIfAbsent(
                    key,
                    new WorkspaceFileItem(
                            "artifact:" + art.getId(),
                            sid,
                            art.getFileName(),
                            art.getMediaType() != null && !art.getMediaType().isBlank()
                                    ? art.getMediaType()
                                    : guessMediaType(art.getFileName()),
                            art.getSizeBytes() == null ? 0L : art.getSizeBytes(),
                            art.getArtifactType() == null
                                    ? classifyOutputCategory(art.getFileName())
                                    : art.getArtifactType(),
                            art.getCreatedAt() == null ? "" : TS.format(art.getCreatedAt())));
        }

        // 排序：PDF 报告与 Markdown 报告优先展示，过程日志靠后
        return dedup.values().stream()
                .sorted(
                        Comparator.comparingInt(
                                        (WorkspaceFileItem item) -> categorySortOrder(item.category()))
                                .thenComparing(WorkspaceFileItem::fileName))
                .toList();
    }

    /** 按受控路径解析物理文件流（供前端统一预览/下载接口使用，严格校验路径越狱与归属）。 */
    public Optional<ResolvedFileStream> resolveWorkspaceFileForStream(
            String operNo, String conversationId, String target) {
        if (target == null || target.isBlank()) {
            return Optional.empty();
        }
        try {
            ResolvedReadTarget resolved = resolveReadablePath(operNo, conversationId, target.trim());
            if (!Files.isRegularFile(resolved.path())) {
                return Optional.empty();
            }
            return Optional.of(
                    new ResolvedFileStream(
                            resolved.path(),
                            resolved.fileName(),
                            guessMediaType(resolved.fileName())));
        } catch (RuntimeException e) {
            log.warn("[SUPERVISOR-FS] 拒绝越权或无效文件预览 target={}: {}", target, e.getMessage());
            return Optional.empty();
        }
    }

    /** 将主智能体写入的文档镜像同步至受控归档区并登记到 jng_task_artifact 与 jng_file_asset。 */
    private String mirrorSupervisorDocToArchive(
            String operNo,
            String conversationId,
            String fileName,
            String normalizedRel,
            byte[] bytes,
            String textContent) {
        try {
            String mediaType = guessMediaType(fileName);
            String artifactId = IdGenerator.artifactId();
            Path archivePath =
                    Path.of(
                                    archiveRoot,
                                    "artifacts",
                                    sanitizeSegment(operNo),
                                    sanitizeSegment(conversationId),
                                    "supervisor",
                                    sanitizeSegment(artifactId),
                                    fileName)
                            .toAbsolutePath()
                            .normalize();
            nasTextWriter.writeAtomicBytes(archivePath, bytes);

            Path archiveBase = Path.of(archiveRoot).toAbsolutePath().normalize();
            String relArchive = archiveBase.relativize(archivePath).toString().replace('\\', '/');
            String summary = truncate(textContent.replaceAll("\\s+", " ").trim(), 300);

            JngTaskArtifactEntity art = new JngTaskArtifactEntity();
            art.setId(artifactId);
            art.setOperNo(operNo == null || operNo.isBlank() ? "default" : operNo);
            art.setConversationId(conversationId);
            art.setTaskSessionId("supervisor");
            art.setStageCode("supervisor_doc");
            art.setArtifactType("SUPERVISOR_DOC");
            art.setFileName(fileName);
            art.setMediaType(mediaType);
            art.setArchiveRelPath(relArchive);
            art.setSha256(sha256Hex(bytes));
            art.setSizeBytes((long) bytes.length);
            art.setSummaryText(summary);
            supervisorTaskRepository.insertArtifact(art);

            // 同步登记到 jng_file_asset，便于前端现有工作区文件列表复用
            JngFileAssetEntity existingAsset =
                    fileAssetMapper.selectOne(
                            new LambdaQueryWrapper<JngFileAssetEntity>()
                                    .eq(JngFileAssetEntity::getConversationId, conversationId)
                                    .eq(JngFileAssetEntity::getResourceType, "SUPERVISOR_DOC")
                                    .eq(JngFileAssetEntity::getRelativePath, normalizedRel)
                                    .last("LIMIT 1"));
            if (existingAsset != null) {
                existingAsset.setFileUrl(archivePath.toString());
                existingAsset.setSizeBytes(bytes.length);
                existingAsset.setMediaType(mediaType);
                fileAssetMapper.updateById(existingAsset);
            } else {
                JngFileAssetEntity asset = new JngFileAssetEntity();
                asset.setId(IdGenerator.fileAssetId());
                asset.setConversationId(conversationId);
                asset.setSessionId("supervisor");
                asset.setResourceType("SUPERVISOR_DOC");
                asset.setRelativePath(normalizedRel);
                asset.setContent("");
                asset.setMediaType(mediaType);
                asset.setSizeBytes(bytes.length);
                asset.setChecksum("");
                asset.setFileUrl(archivePath.toString());
                fileAssetMapper.insert(asset);
            }
            return artifactId;
        } catch (Exception e) {
            log.warn("[SUPERVISOR-FS] 镜像归档主智能体文档失败 fileName={}", fileName, e);
            return null;
        }
    }

    /** 解析可读路径并执行严格归属校验与路径越狱拦截。 */
    private ResolvedReadTarget resolveReadablePath(String operNo, String conversationId, String target) {
        // 1. 归档产物：artifact:<id> 或 art-...
        if (target.startsWith("artifact:") || target.startsWith("art-")) {
            String artifactId = target.startsWith("artifact:") ? target.substring("artifact:".length()).trim() : target;
            JngTaskArtifactEntity art =
                    supervisorTaskRepository
                            .findOwnedArtifact(artifactId, conversationId, operNo)
                            .orElseThrow(() -> new IllegalArgumentException("未找到属于当前对话的归档产物: " + artifactId));
            Path archiveBase = Path.of(archiveRoot).toAbsolutePath().normalize();
            Path physical = archiveBase.resolve(art.getArchiveRelPath()).normalize();
            if (!physical.startsWith(archiveBase)) {
                throw new SecurityException("归档路径越界");
            }
            return new ResolvedReadTarget(physical, art.getFileName(), false);
        }

        // 2. 子任务 output/ 只读目录：tasks/<sessionId>/output/<rel>
        if (target.startsWith("tasks/")) {
            String[] parts = target.split("/", 4);
            if (parts.length < 4 || !"output".equals(parts[2])) {
                throw new IllegalArgumentException("子任务目录仅允许只读访问 tasks/<sessionId>/output/<fileName>");
            }
            String sessionId = parts[1];
            String relFile = parts[3];
            supervisorTaskRepository
                    .findOwnedSession(sessionId, conversationId, operNo)
                    .filter(session -> RecordStatus.SUCCEEDED.equals(session.getStatus()))
                    .orElseThrow(() -> new IllegalArgumentException("无权访问目标子任务输出目录: " + sessionId));
            Path outputRoot =
                    resolveConversationTasksRoot(operNo, conversationId)
                            .resolve(sanitizeSegment(sessionId))
                            .resolve("output")
                            .normalize();
            Path resolved = outputRoot.resolve(relFile).normalize();
            if (!resolved.startsWith(outputRoot)) {
                throw new SecurityException("非法路径穿越");
            }
            return new ResolvedReadTarget(resolved, resolved.getFileName().toString(), false);
        }

        // 3. 主智能体工作区：supervisor/<rel> 或裸文件名
        String rel = target.startsWith("supervisor/") ? target.substring("supervisor/".length()) : target;
        Path supRoot = resolveSupervisorRoot(operNo, conversationId);
        Path resolved = supRoot.resolve(rel).normalize();
        if (!resolved.startsWith(supRoot)) {
            throw new SecurityException("非法路径穿越，仅允许访问当前对话工作区");
        }
        return new ResolvedReadTarget(resolved, resolved.getFileName().toString(), true);
    }

    /** 解析主智能体专属可写目录路径，拒绝写向子任务归档区或越界路径。 */
    private Path resolveSupervisorWritablePath(String operNo, String conversationId, String rawRelPath) {
        if (rawRelPath == null || rawRelPath.isBlank()) {
            throw new IllegalArgumentException("file_path 不能为空，例如 综合对比报告.md");
        }
        String trimmed = rawRelPath.trim().replace('\\', '/');
        if (trimmed.startsWith("artifact:") || trimmed.startsWith("art-") || trimmed.startsWith("tasks/")) {
            throw new IllegalArgumentException(
                    "子智能体归档产物与任务输出目录为只读留痕区，禁止直接修改！请在 supervisor/ 目录下创建或编辑汇总/修订文档（例如 修订报告.md）。");
        }
        if (trimmed.startsWith("supervisor/")) {
            trimmed = trimmed.substring("supervisor/".length());
        }
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isBlank() || trimmed.contains("..")) {
            throw new IllegalArgumentException("非法的相对文件路径: " + rawRelPath);
        }
        Path supRoot = resolveSupervisorRoot(operNo, conversationId);
        Path target = supRoot.resolve(trimmed).normalize();
        if (!target.startsWith(supRoot) || target.equals(supRoot)) {
            throw new SecurityException("路径越界，禁止写入主智能体工作区之外");
        }
        return target;
    }

    /** 读取纯文本，或自动通过 PDFBox / POI 提取 PDF、XLSX 文本内容。 */
    private String extractReadableText(Path path) {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            try (PDDocument doc = PDDocument.load(path.toFile())) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                return stripper.getText(doc);
            } catch (IOException e) {
                throw new IllegalStateException("提取 PDF 文本失败: " + e.getMessage(), e);
            }
        }
        if (lower.endsWith(".xlsx")) {
            return extractXlsxText(path);
        }
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取文本文件失败: " + e.getMessage(), e);
        }
    }

    /** 通过 Apache POI 提取 Excel (.xlsx) 各工作表的制表符分隔文本。 */
    private String extractXlsxText(Path path) {
        DataFormatter formatter = new DataFormatter();
        StringBuilder sb = new StringBuilder();
        try (InputStream in = Files.newInputStream(path);
                XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            for (int s = 0; s < workbook.getNumberOfSheets(); s++) {
                Sheet sheet = workbook.getSheetAt(s);
                if (s > 0) {
                    sb.append('\n');
                }
                sb.append("## Sheet: ").append(sheet.getSheetName()).append('\n');
                for (Row row : sheet) {
                    if (row == null) {
                        continue;
                    }
                    int lastCell = row.getLastCellNum();
                    if (lastCell <= 0) {
                        continue;
                    }
                    for (int c = 0; c < lastCell; c++) {
                        if (c > 0) {
                            sb.append('\t');
                        }
                        Cell cell = row.getCell(c);
                        sb.append(cell == null ? "" : formatter.formatCellValue(cell));
                    }
                    sb.append('\n');
                }
            }
            return sb.toString();
        } catch (IOException e) {
            throw new IllegalStateException("提取 XLSX 文本失败: " + e.getMessage(), e);
        }
    }

    /** 按操作员和对话定位主智能体工作目录。 */
    private Path resolveSupervisorRoot(String operNo, String conversationId) {
        return Path.of(
                        workspaceRoot,
                        sanitizeSegment(operNo),
                        sanitizeSegment(conversationId),
                        "supervisor")
                .toAbsolutePath()
                .normalize();
    }

    /** 按操作员和对话定位子任务根目录。 */
    private Path resolveConversationTasksRoot(String operNo, String conversationId) {
        return Path.of(
                        workspaceRoot,
                        sanitizeSegment(operNo),
                        sanitizeSegment(conversationId),
                        "tasks")
                .toAbsolutePath()
                .normalize();
    }

    /** 清洗路径段，缺失时使用默认目录名。 */
    private String sanitizeSegment(String value) {
        if (value == null || value.isBlank()) {
            return "default";
        }
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** 读取文件大小，无法获取时返回零。 */
    private long safeSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException e) {
            return 0L;
        }
    }

    /** 读取并格式化文件修改时间，无法获取时返回空串。 */
    private String safeLastModified(Path path) {
        try {
            Instant instant = Files.getLastModifiedTime(path).toInstant();
            return TS.format(LocalDateTime.ofInstant(instant, ZoneId.systemDefault()));
        } catch (IOException e) {
            return "";
        }
    }

    /** 统计待替换文本不重叠的匹配次数。 */
    private int countOccurrences(String text, String sub) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    /** 按文件扩展名推断预览与下载的媒体类型。 */
    private String guessMediaType(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (lower.endsWith(".md")) {
            return "text/markdown";
        }
        if (lower.endsWith(".json")) {
            return "application/json";
        }
        if (lower.endsWith(".csv")) {
            return "text/csv";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        return "text/plain";
    }

    /** 按文件名识别报告、名单与新旧格式的分析过程。 */
    String classifyOutputCategory(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return "REPORT_PDF";
        }
        if (lower.endsWith(".xlsx")) {
            return "REPORT_XLSX";
        }
        if (lower.endsWith("_分析过程.md") || lower.endsWith("_分析过程.txt")) {
            return "ANALYSIS";
        }
        if (lower.endsWith(".md")) {
            return "REPORT_MD";
        }
        return "OUTPUT_FILE";
    }

    /** 确定工作区列表中各类文件的展示顺序。 */
    private int categorySortOrder(String category) {
        if (category == null) {
            return 50;
        }
        return switch (category) {
            case "REPORT_PDF" -> 1;
            case "REPORT_XLSX" -> 2;
            case "REPORT_MD" -> 3;
            case "SUPERVISOR_DOC" -> 4;
            case "OUTPUT_FILE" -> 5;
            case "ANALYSIS" -> 9;
            default -> 20;
        };
    }

    /** 截断工作区摘要并标记省略部分。 */
    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }

    /** 计算归档内容的 SHA-256 校验值。 */
    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) {
            return "";
        }
    }

    /** 已校验归属和路径的工作区读取目标。 */
    private record ResolvedReadTarget(Path path, String fileName, boolean writable) {}

    /** 归档下载所需的产物元数据与物理路径。 */
    public record ResolvedArtifactDownload(JngTaskArtifactEntity artifact, Path physicalPath) {}

    /** 统一工作区列表中的文件及其读取目标。 */
    public record WorkspaceFileItem(
            String target,
            String sessionId,
            String fileName,
            String mediaType,
            long sizeBytes,
            String category,
            String updatedAt) {}

    /** 预览与下载需要的文件路径、名称和媒体类型。 */
    public record ResolvedFileStream(Path physicalPath, String fileName, String mediaType) {}

    /** 工作区文件下载结果记录：文件名 + 字节内容。 */
    public record WorkspaceFileDownload(String fileName, byte[] bytes) {}
}
