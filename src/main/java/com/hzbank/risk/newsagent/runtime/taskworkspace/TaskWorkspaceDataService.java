package com.hzbank.risk.newsagent.runtime.taskworkspace;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * 子智能体任务级工作区（{@code tasks/<sessionId>/work/}）路径受限数据服务。
 *
 * <p>提供不依赖 Docker/OpenSandbox 的确定性大 JSON 文件浏览、分页读取、字段过滤与逐条排查台账覆盖率核对能力；
 * 所有文件操作严格限制在当前任务的 {@code work/} 根目录内，禁止路径穿越或跨任务访问。
 */
@Slf4j
public class TaskWorkspaceDataService {

    /** 落盘大工具结果子目录名。 */
    public static final String TOOL_RESULTS_DIR = "tool_results";

    /** 排查判定台账子目录名。 */
    public static final String LEDGERS_DIR = "ledgers";

    /** 默认每页读取条数。 */
    public static final int DEFAULT_PAGE_LIMIT = 25;

    /** 单页最大允许读取条数，防止再次撑爆模型上下文。 */
    public static final int MAX_PAGE_LIMIT = 50;

    private static final int MAX_SAMPLE_ITEMS = 10;
    private static final int MAX_MISSING_IDS_PREVIEW = 100;

    private final ObjectMapper objectMapper;
    private final ObjectMapper prettyMapper;

    public TaskWorkspaceDataService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.prettyMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /** 列出当前任务 {@code work/} 下所有落盘工具结果与排查台账文件。 */
    public Map<String, Object> listWorkFiles(Path taskWorkDir) {
        Path normalizedRoot = ensureWorkRoot(taskWorkDir);
        List<Map<String, Object>> toolResultFiles = scanSubdir(normalizedRoot, TOOL_RESULTS_DIR, true);
        List<Map<String, Object>> ledgerFiles = scanSubdir(normalizedRoot, LEDGERS_DIR, false);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("tool_result_files", toolResultFiles);
        response.put("ledger_files", ledgerFiles);
        response.put("total_files", toolResultFiles.size() + ledgerFiles.size());
        return response;
    }

    /**
     * 按记录条数确定性分页读取落盘 JSON 中的数组字段。
     *
     * @param taskWorkDir 当前任务隔离 {@code work/} 根目录
     * @param fileRef     相对 {@code work/} 的文件路径（如 {@code tool_results/001_search.json}）
     * @param arrayPath   点分数组路径（如 {@code result}、{@code result.nodes}；为空时自动定位最大数组）
     * @param offset      0-based 起始下标，默认 0
     * @param limit       每页条数，默认 25，最大 50
     */
    public Map<String, Object> readJsonPage(
            Path taskWorkDir, String fileRef, String arrayPath, Integer offset, Integer limit) {
        Path targetFile = resolveContainedFile(taskWorkDir, fileRef);
        JsonNode rootNode = readJsonNode(targetFile);
        ResolvedArray resolved = resolveArrayNode(rootNode, arrayPath);

        int safeOffset = offset == null ? 0 : Math.max(0, offset);
        int safeLimit = limit == null ? DEFAULT_PAGE_LIMIT : Math.max(1, Math.min(limit, MAX_PAGE_LIMIT));
        int total = resolved.arrayNode().size();
        int end = Math.min(total, safeOffset + safeLimit);

        List<Object> pageItems = new ArrayList<>();
        for (int i = safeOffset; i < end; i++) {
            pageItems.add(objectMapper.convertValue(resolved.arrayNode().get(i), Object.class));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("file_ref", normalizeRef(fileRef));
        response.put("array_path", resolved.resolvedPath());
        response.put("total", total);
        response.put("offset", safeOffset);
        response.put("limit", safeLimit);
        response.put("returned", pageItems.size());
        response.put("has_more", end < total);
        response.put("next_offset", end < total ? end : null);
        response.put("items", pageItems);
        return response;
    }

    /**
     * 在 Java 侧对落盘 JSON 数组执行 100% 确定性的关键词/字段过滤，并可选另存为新文件。
     */
    public Map<String, Object> filterJson(
            Path taskWorkDir,
            String fileRef,
            String arrayPath,
            List<String> fields,
            List<String> includeKeywords,
            List<String> excludeKeywords,
            String saveAs) {
        Path normalizedRoot = ensureWorkRoot(taskWorkDir);
        Path targetFile = resolveContainedFile(normalizedRoot, fileRef);
        JsonNode rootNode = readJsonNode(targetFile);
        ResolvedArray resolved = resolveArrayNode(rootNode, arrayPath);

        List<String> cleanFields = cleanStrings(fields);
        List<String> cleanIncludes = cleanLowerStrings(includeKeywords);
        List<String> cleanExcludes = cleanLowerStrings(excludeKeywords);

        List<Object> matched = new ArrayList<>();
        List<Object> excluded = new ArrayList<>();

        for (JsonNode item : resolved.arrayNode()) {
            String corpus = buildSearchCorpus(item, cleanFields).toLowerCase(Locale.ROOT);
            boolean includeHit = cleanIncludes.isEmpty() || containsAny(corpus, cleanIncludes);
            boolean excludeHit = !cleanExcludes.isEmpty() && containsAny(corpus, cleanExcludes);
            Object converted = objectMapper.convertValue(item, Object.class);
            if (includeHit && !excludeHit) {
                matched.add(converted);
            } else {
                excluded.add(converted);
            }
        }

        String savedRef = null;
        if (saveAs != null && !saveAs.isBlank()) {
            String safeFileName = sanitizeFileName(saveAs);
            if (!safeFileName.endsWith(".json")) {
                safeFileName = safeFileName + ".json";
            }
            Path outDir = normalizedRoot.resolve(TOOL_RESULTS_DIR).normalize();
            ensureDir(outDir);
            Path outFile = outDir.resolve(safeFileName).normalize();
            ensureContained(normalizedRoot, outFile);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("source_file_ref", normalizeRef(fileRef));
            payload.put("array_path", resolved.resolvedPath());
            payload.put("fields", cleanFields);
            payload.put("include_keywords", cleanStrings(includeKeywords));
            payload.put("exclude_keywords", cleanStrings(excludeKeywords));
            payload.put("total_items", resolved.arrayNode().size());
            payload.put("matched_count", matched.size());
            payload.put("excluded_count", excluded.size());
            payload.put("items", matched);
            payload.put("excluded_items", excluded);
            writeJsonAtomic(outFile, payload);
            savedRef = TOOL_RESULTS_DIR + "/" + safeFileName;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("source_file_ref", normalizeRef(fileRef));
        response.put("array_path", resolved.resolvedPath());
        response.put("total_items", resolved.arrayNode().size());
        response.put("matched_count", matched.size());
        response.put("excluded_count", excluded.size());
        response.put("saved_file_ref", savedRef);
        response.put("sample_matched", matched.subList(0, Math.min(MAX_SAMPLE_ITEMS, matched.size())));
        response.put("sample_excluded", excluded.subList(0, Math.min(MAX_SAMPLE_ITEMS, excluded.size())));
        return response;
    }

    /**
     * 记录一批候选记录的逐条审阅判定（retain / exclude）至任务台账文件，
     * 并自动按传导优先级（直接 > 间接 > 传导）确定性去重合并。
     */
    public synchronized Map<String, Object> recordScreeningDecisions(
            Path taskWorkDir,
            String ledgerName,
            String sourceFileRef,
            String arrayPath,
            String idField,
            List<Map<String, Object>> decisions) {
        Path normalizedRoot = ensureWorkRoot(taskWorkDir);
        String safeLedger = sanitizeFileName(
                ledgerName == null || ledgerName.isBlank() ? "screening_ledger" : ledgerName);
        if (!safeLedger.endsWith(".json")) {
            safeLedger = safeLedger + ".json";
        }
        Path ledgersDir = normalizedRoot.resolve(LEDGERS_DIR).normalize();
        ensureDir(ledgersDir);
        Path ledgerFile = ledgersDir.resolve(safeLedger).normalize();
        ensureContained(normalizedRoot, ledgerFile);

        Map<String, Map<String, Object>> entries = loadLedgerEntries(ledgerFile);
        String sourceTag = sourceFileRef == null ? "" : normalizeRef(sourceFileRef);
        int accepted = 0;

        if (decisions != null) {
            for (Map<String, Object> raw : decisions) {
                if (raw == null) {
                    continue;
                }
                String id = str(raw.get("id"));
                if (id.isEmpty()) {
                    id = str(raw.get("custNo"));
                }
                if (id.isEmpty()) {
                    id = str(raw.get("cust_no"));
                }
                if (id.isEmpty()) {
                    continue;
                }
                String decision = normalizeDecision(str(raw.get("decision")));
                String conductionType = normalizeConductionType(
                        firstNonBlank(str(raw.get("conduction_type")), str(raw.get("conductionType"))));
                String reason = str(raw.get("reason"));
                String custName = firstNonBlank(str(raw.get("cust_name")), str(raw.get("custName")));
                String industryAgg = firstNonBlank(str(raw.get("industry_agg")), str(raw.get("industryAgg")));

                Map<String, Object> incoming = new LinkedHashMap<>();
                incoming.put("id", id);
                incoming.put("decision", decision);
                if (!conductionType.isEmpty()) {
                    incoming.put("conduction_type", conductionType);
                }
                if (!reason.isEmpty()) {
                    incoming.put("reason", reason);
                }
                if (!custName.isEmpty()) {
                    incoming.put("cust_name", custName);
                }
                if (!industryAgg.isEmpty()) {
                    incoming.put("industry_agg", industryAgg);
                }
                if (!sourceTag.isEmpty()) {
                    incoming.put("source_file_ref", sourceTag);
                }
                incoming.put("updated_at", Instant.now().toString());

                entries.merge(id, incoming, TaskWorkspaceDataService::mergeLedgerEntry);
                accepted++;
            }
        }

        // 稳定按 id 升序落盘
        Map<String, Map<String, Object>> sortedEntries = new TreeMap<>(entries);
        Map<String, Object> ledgerDoc = new LinkedHashMap<>();
        ledgerDoc.put("ledger_name", safeLedger.replaceFirst("\\.json$", ""));
        ledgerDoc.put("updated_at", Instant.now().toString());
        ledgerDoc.put("total_entries", sortedEntries.size());
        ledgerDoc.put("entries", sortedEntries);
        writeJsonAtomic(ledgerFile, ledgerDoc);

        long retainedCount = sortedEntries.values().stream()
                .filter(e -> "retain".equals(e.get("decision")))
                .count();
        long excludedCount = sortedEntries.size() - retainedCount;

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("ledger_name", ledgerDoc.get("ledger_name"));
        response.put("ledger_file", LEDGERS_DIR + "/" + safeLedger);
        response.put("accepted_count", accepted);
        response.put("total_entries", sortedEntries.size());
        response.put("total_retained", retainedCount);
        response.put("total_excluded", excludedCount);

        if (sourceFileRef != null && !sourceFileRef.isBlank()) {
            Path maybeFile = normalizedRoot.resolve(normalizeRef(sourceFileRef)).normalize();
            if (maybeFile.startsWith(normalizedRoot) && Files.isRegularFile(maybeFile)) {
                Set<String> sourceIds = extractSourceIds(normalizedRoot, sourceFileRef, arrayPath, idField);
                long covered = sourceIds.stream().filter(sortedEntries::containsKey).count();
                response.put("source_file_ref", normalizeRef(sourceFileRef));
                response.put("source_total_ids", sourceIds.size());
                response.put("covered_ids", covered);
                response.put("remaining_missing_count", sourceIds.size() - covered);
            }
        }
        return response;
    }

    /**
     * 核对指定落盘源文件中的所有唯一 ID 是否均已在台账中交代去向（100% 覆盖率审计）。
     */
    public Map<String, Object> verifyScreeningLedger(
            Path taskWorkDir,
            String ledgerName,
            String sourceFileRef,
            String arrayPath,
            String idField) {
        Path normalizedRoot = ensureWorkRoot(taskWorkDir);
        String safeLedger = sanitizeFileName(
                ledgerName == null || ledgerName.isBlank() ? "screening_ledger" : ledgerName);
        if (!safeLedger.endsWith(".json")) {
            safeLedger = safeLedger + ".json";
        }
        Path ledgerFile = normalizedRoot.resolve(LEDGERS_DIR).resolve(safeLedger).normalize();
        ensureContained(normalizedRoot, ledgerFile);
        Map<String, Map<String, Object>> entries = new TreeMap<>(loadLedgerEntries(ledgerFile));

        List<Map<String, Object>> retainedItems = new ArrayList<>();
        int excludedCount = 0;
        for (Map<String, Object> entry : entries.values()) {
            if ("retain".equals(entry.get("decision"))) {
                retainedItems.add(entry);
            } else {
                excludedCount++;
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("ledger_name", safeLedger.replaceFirst("\\.json$", ""));
        response.put("ledger_file", LEDGERS_DIR + "/" + safeLedger);
        response.put("total_entries", entries.size());
        response.put("retained_count", retainedItems.size());
        response.put("excluded_count", excludedCount);
        response.put("retained_items", retainedItems);

        if (sourceFileRef != null && !sourceFileRef.isBlank()) {
            Set<String> sourceIds = extractSourceIds(normalizedRoot, sourceFileRef, arrayPath, idField);
            List<String> missingIds = new ArrayList<>();
            for (String id : sourceIds) {
                if (!entries.containsKey(id)) {
                    missingIds.add(id);
                }
            }
            int covered = sourceIds.size() - missingIds.size();
            boolean complete = missingIds.isEmpty();
            response.put("source_file_ref", normalizeRef(sourceFileRef));
            response.put("source_total_ids", sourceIds.size());
            response.put("covered_ids", covered);
            response.put("missing_count", missingIds.size());
            response.put("coverage_complete", complete);
            response.put(
                    "missing_ids",
                    missingIds.subList(0, Math.min(MAX_MISSING_IDS_PREVIEW, missingIds.size())));
            if (!complete) {
                response.put(
                        "action_required",
                        "仍有 " + missingIds.size() + " 条候选记录尚未记录判定去向，请使用 task_read_json_page 补齐核查后再调用 task_record_screening_decisions。");
            }
        } else {
            response.put("coverage_complete", true);
        }
        return response;
    }

    /**
     * 合并同一 ID 的台账判定：
     * <ul>
     *   <li>不同来源文件：retain 优于 exclude（任一来源命中即保留）；</li>
     *   <li>相同来源文件：后提交的更新覆盖前者；</li>
     *   <li>同为 retain 时：传导类型按 {@code 直接(3) > 间接(2) > 传导(1)} 取最高级。</li>
     * </ul>
     */
    private static Map<String, Object> mergeLedgerEntry(
            Map<String, Object> existing, Map<String, Object> incoming) {
        String existingSource = str(existing.get("source_file_ref"));
        String incomingSource = str(incoming.get("source_file_ref"));
        boolean sameSource = !existingSource.isEmpty() && existingSource.equals(incomingSource);

        String existingDecision = str(existing.get("decision"));
        String incomingDecision = str(incoming.get("decision"));

        if (sameSource) {
            return incoming;
        }
        if ("retain".equals(existingDecision) && !"retain".equals(incomingDecision)) {
            return existing;
        }
        if (!"retain".equals(existingDecision) && "retain".equals(incomingDecision)) {
            return incoming;
        }
        if ("retain".equals(existingDecision) && "retain".equals(incomingDecision)) {
            String bestType = pickHigherConduction(
                    str(existing.get("conduction_type")), str(incoming.get("conduction_type")));
            Map<String, Object> merged = new LinkedHashMap<>(existing);
            merged.putAll(incoming);
            if (!bestType.isEmpty()) {
                merged.put("conduction_type", bestType);
            }
            String mergedSources = existingSource.isEmpty()
                    ? incomingSource
                    : (incomingSource.isEmpty() || existingSource.contains(incomingSource)
                            ? existingSource
                            : existingSource + "," + incomingSource);
            if (!mergedSources.isEmpty()) {
                merged.put("source_file_ref", mergedSources);
            }
            return merged;
        }
        return incoming;
    }

    private static String pickHigherConduction(String a, String b) {
        return conductionRank(a) >= conductionRank(b) ? a : b;
    }

    private static int conductionRank(String type) {
        if ("直接".equals(type)) {
            return 3;
        }
        if ("间接".equals(type)) {
            return 2;
        }
        if ("传导".equals(type)) {
            return 1;
        }
        return 0;
    }

    private static String normalizeDecision(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        if ("retain".equals(lower) || "keep".equals(lower) || "include".equals(lower) || "纳入".equals(raw) || "保留".equals(raw)) {
            return "retain";
        }
        if ("exclude".equals(lower) || "drop".equals(lower) || "skip".equals(lower) || "剔除".equals(raw) || "排除".equals(raw)) {
            return "exclude";
        }
        throw new IllegalArgumentException("decision 仅支持 'retain' 或 'exclude'，收到: " + raw);
    }

    private static String normalizeConductionType(String raw) {
        if (raw.isEmpty()) {
            return "";
        }
        if (raw.contains("直接")) {
            return "直接";
        }
        if (raw.contains("间接")) {
            return "间接";
        }
        if (raw.contains("传导")) {
            return "传导";
        }
        return raw;
    }

    /** 从指定落盘 JSON 文件数组中提取去重有序 ID 集合。 */
    private Set<String> extractSourceIds(
            Path normalizedRoot, String sourceFileRef, String arrayPath, String idField) {
        Path sourceFile = resolveContainedFile(normalizedRoot, sourceFileRef);
        JsonNode rootNode = readJsonNode(sourceFile);
        ResolvedArray resolved = resolveArrayNode(rootNode, arrayPath);
        String effectiveField = (idField == null || idField.isBlank()) ? "custNo" : idField.trim();

        Set<String> ids = new TreeSet<>();
        for (JsonNode item : resolved.arrayNode()) {
            if (item == null || item.isNull()) {
                continue;
            }
            String value = "";
            if (item.isObject()) {
                JsonNode fieldNode = item.get(effectiveField);
                if (fieldNode == null && "custNo".equals(effectiveField)) {
                    fieldNode = item.get("cust_no");
                }
                if (fieldNode == null && "cust_no".equals(effectiveField)) {
                    fieldNode = item.get("custNo");
                }
                if (fieldNode != null && !fieldNode.isNull()) {
                    value = fieldNode.asText("").trim();
                }
            } else if (item.isValueNode()) {
                value = item.asText("").trim();
            }
            if (!value.isEmpty()) {
                ids.add(value);
            }
        }
        return ids;
    }

    /** 扫描指定子目录的文件摘要。 */
    private List<Map<String, Object>> scanSubdir(Path normalizedRoot, String subDir, boolean inspectArrays) {
        Path dir = normalizedRoot.resolve(subDir).normalize();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<Map<String, Object>> items = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .forEach(
                            file -> {
                                Map<String, Object> info = new LinkedHashMap<>();
                                info.put("file_ref", subDir + "/" + file.getFileName());
                                info.put("file_name", file.getFileName().toString());
                                info.put("size_bytes", safeSize(file));
                                if (inspectArrays && file.getFileName().toString().endsWith(".json")) {
                                    try {
                                        JsonNode node = readJsonNode(file);
                                        info.put("arrays", inspectArrays(node));
                                    } catch (Exception e) {
                                        log.debug("跳过非 JSON 文件摘要解析: {}", file.getFileName());
                                    }
                                }
                                items.add(info);
                            });
        } catch (IOException e) {
            log.warn("遍历任务工作区子目录失败: {}", dir, e);
        }
        return items;
    }

    /** 递归发现 JSON 中所有数组路径及其元素数量与字段列表（供卸载摘要与文件清单使用）。 */
    public static List<Map<String, Object>> inspectArrays(JsonNode root) {
        List<Map<String, Object>> arrays = new ArrayList<>();
        collectArrays(root, "", 0, arrays);
        return arrays;
    }

    private static void collectArrays(
            JsonNode node, String path, int depth, List<Map<String, Object>> out) {
        if (node == null || depth > 4) {
            return;
        }
        if (node.isArray()) {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("path", path.isEmpty() ? "$" : path);
            meta.put("total_items", node.size());
            Set<String> fieldNames = new LinkedHashSet<>();
            int sampleCheck = Math.min(node.size(), 5);
            for (int i = 0; i < sampleCheck; i++) {
                JsonNode el = node.get(i);
                if (el != null && el.isObject()) {
                    el.fieldNames().forEachRemaining(fieldNames::add);
                }
            }
            if (!fieldNames.isEmpty()) {
                meta.put("item_fields", new ArrayList<>(fieldNames));
            }
            out.add(meta);
            return;
        }
        if (node.isObject()) {
            node.fields().forEachRemaining(
                    entry -> {
                        String nextPath = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
                        collectArrays(entry.getValue(), nextPath, depth + 1, out);
                    });
        }
    }

    /** 按路径（或自动探测最大数组）定位 JSON 数组节点。 */
    private ResolvedArray resolveArrayNode(JsonNode root, String arrayPath) {
        if (arrayPath != null && !arrayPath.isBlank() && !"$".equals(arrayPath.trim())) {
            String cleanPath = arrayPath.trim();
            if (cleanPath.startsWith("$.")) {
                cleanPath = cleanPath.substring(2);
            }
            JsonNode cursor = root;
            for (String segment : cleanPath.split("\\.")) {
                if (segment.isBlank()) {
                    continue;
                }
                if (cursor == null || !cursor.isObject() || !cursor.has(segment)) {
                    throw new IllegalArgumentException("JSON 中不存在路径: " + arrayPath);
                }
                cursor = cursor.get(segment);
            }
            if (cursor == null || !cursor.isArray()) {
                throw new IllegalArgumentException("路径 " + arrayPath + " 对应的节点不是数组");
            }
            return new ResolvedArray(cleanPath, cursor);
        }
        if (root.isArray()) {
            return new ResolvedArray("$", root);
        }
        // 自动定位元素数量最多的数组（适配 {success, result: [...]} / {result: {nodes: [...], edges: [...]}} 等常见结构）
        List<ResolvedArray> candidates = new ArrayList<>();
        findArrayCandidates(root, "", 0, candidates);
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("JSON 文件中未找到可分页的数组字段");
        }
        candidates.sort(
                Comparator.comparingInt((ResolvedArray a) -> a.arrayNode().size())
                        .reversed()
                        .thenComparing(ResolvedArray::resolvedPath));
        return candidates.get(0);
    }

    private static void findArrayCandidates(
            JsonNode node, String path, int depth, List<ResolvedArray> out) {
        if (node == null || depth > 4) {
            return;
        }
        if (node.isArray()) {
            out.add(new ResolvedArray(path.isEmpty() ? "$" : path, node));
            return;
        }
        if (node.isObject()) {
            node.fields().forEachRemaining(
                    entry -> {
                        String nextPath = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
                        findArrayCandidates(entry.getValue(), nextPath, depth + 1, out);
                    });
        }
    }

    private static String buildSearchCorpus(JsonNode item, List<String> fields) {
        if (item == null || item.isNull()) {
            return "";
        }
        if (!item.isObject()) {
            return item.asText("");
        }
        StringBuilder sb = new StringBuilder();
        if (fields.isEmpty()) {
            item.fields().forEachRemaining(
                    e -> {
                        if (e.getValue() != null && !e.getValue().isNull()) {
                            sb.append(e.getValue().asText("")).append(' ');
                        }
                    });
        } else {
            for (String f : fields) {
                JsonNode val = item.get(f);
                if (val != null && !val.isNull()) {
                    sb.append(val.asText("")).append(' ');
                }
            }
        }
        return sb.toString();
    }

    private static boolean containsAny(String corpus, List<String> lowerKeywords) {
        for (String kw : lowerKeywords) {
            if (corpus.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Map<String, Object>> loadLedgerEntries(Path ledgerFile) {
        if (!Files.isRegularFile(ledgerFile)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> raw =
                    objectMapper.readValue(ledgerFile.toFile(), new TypeReference<>() {});
            Object entriesObj = raw.get("entries");
            if (entriesObj instanceof Map<?, ?>) {
                return objectMapper.convertValue(
                        entriesObj, new TypeReference<Map<String, Map<String, Object>>>() {});
            }
            return new LinkedHashMap<>();
        } catch (Exception e) {
            log.warn("读取历史台账文件失败，将以空台账重建: {}", ledgerFile.getFileName(), e);
            return new LinkedHashMap<>();
        }
    }

    private JsonNode readJsonNode(Path targetFile) {
        try {
            return objectMapper.readTree(Files.readString(targetFile, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalArgumentException("无法解析 JSON 文件: " + targetFile.getFileName() + " (" + e.getMessage() + ")", e);
        }
    }

    private void writeJsonAtomic(Path targetFile, Object payload) {
        try {
            String json = prettyMapper.writeValueAsString(payload);
            Path tmp = targetFile.resolveSibling(targetFile.getFileName() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            Files.move(tmp, targetFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("写入任务工作区文件失败: " + targetFile.getFileName(), e);
        }
    }

    /** 路径越狱防护：校验相对路径必须严格落在当前任务 {@code work/} 目录内且存在。 */
    public Path resolveContainedFile(Path taskWorkDir, String fileRef) {
        Path normalizedRoot = ensureWorkRoot(taskWorkDir);
        if (fileRef == null || fileRef.isBlank()) {
            throw new IllegalArgumentException("file_ref 不能为空");
        }
        String normalizedRef = normalizeRef(fileRef);
        if (normalizedRef.startsWith("/") || normalizedRef.contains("\0") || normalizedRef.contains("..")) {
            throw new IllegalArgumentException("非法文件路径: " + fileRef);
        }
        Path candidate = normalizedRoot.resolve(normalizedRef).normalize();
        ensureContained(normalizedRoot, candidate);
        if (!Files.isRegularFile(candidate)) {
            throw new IllegalArgumentException("文件不存在: " + normalizedRef);
        }
        try {
            Path realRoot = normalizedRoot.toRealPath();
            Path realCandidate = candidate.toRealPath();
            if (!realCandidate.startsWith(realRoot)) {
                throw new IllegalArgumentException("拒绝访问任务工作区之外的符号链接路径: " + fileRef);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("无法访问文件: " + normalizedRef, e);
        }
        return candidate;
    }

    private static Path ensureWorkRoot(Path taskWorkDir) {
        if (taskWorkDir == null) {
            throw new IllegalStateException("任务工作区目录未初始化");
        }
        Path normalized = taskWorkDir.toAbsolutePath().normalize();
        ensureDir(normalized);
        return normalized;
    }

    private static void ensureDir(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建任务工作区目录: " + dir, e);
        }
    }

    private static void ensureContained(Path root, Path target) {
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("路径越权：目标不在当前任务工作区范围内");
        }
    }

    private static String normalizeRef(String fileRef) {
        String s = fileRef.trim().replace('\\', '/');
        while (s.startsWith("./")) {
            s = s.substring(2);
        }
        return s;
    }

    private static String sanitizeFileName(String raw) {
        String cleaned = raw.trim().replaceAll("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]", "_");
        cleaned = cleaned.replaceAll("_+", "_");
        if (cleaned.isBlank() || ".".equals(cleaned) || "..".equals(cleaned)) {
            return "file_" + System.currentTimeMillis();
        }
        return cleaned.length() > 80 ? cleaned.substring(0, 80) : cleaned;
    }

    private static List<String> cleanStrings(List<String> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String s : list) {
            if (s != null && !s.isBlank()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private static List<String> cleanLowerStrings(List<String> list) {
        return cleanStrings(list).stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static String firstNonBlank(String a, String b) {
        return !a.isEmpty() ? a : b;
    }

    private static long safeSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException e) {
            return 0L;
        }
    }

    private record ResolvedArray(String resolvedPath, JsonNode arrayNode) {}
}
