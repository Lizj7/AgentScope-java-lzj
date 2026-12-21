package com.hzbank.risk.newsagent.controller.platform;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngFileAssetEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngFileAssetMapper;
import com.hzbank.risk.newsagent.service.platform.TitleGenerateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 文件资产相关接口控制器，按本地路径读取并返回文件。 */
@RestController
@RequestMapping("/api/v1/fileAssets")
@Slf4j
@RequiredArgsConstructor
public class FileAssetController {

    private final JngFileAssetMapper fileAssetMapper;

    private final JngAgentSessionMapper agentSessionMapper;

    private final TitleGenerateService titleGenerateService;

    /**
     * 按本地绝对路径以浏览器标准方式下载文件。
     *
     * <p>使用 FileSystemResource 作为响应体，Spring MVC 原生支持该类型，
     * Content-Type 固定为 application/octet-stream，Content-Disposition 设为 attachment，
     * 确保浏览器触发下载而非内联显示。
     */
    @GetMapping("/getFile")
    public ResponseEntity<Resource> downloadFileAsset(@RequestParam("path") String path) {
        if (StrUtil.isBlank(path)) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }

        File file = new File(path);
        if (!file.exists() || !file.isFile()) {
            throw new ResourceNotFoundException(ErrorMessages.RESOURCE_NOT_FOUND);
        }

        String fileName = file.getName();
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        Resource resource = new FileSystemResource(file);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(encodedName, StandardCharsets.UTF_8).build());
        headers.setContentLength(file.length());
        headers.set("X-Content-Type-Options", "nosniff");

        return ResponseEntity.ok().headers(headers).body(resource);
    }

    /**
     * 按会话 ID 预览成功任务和主控的文件资产，以文件夹结构返回。
     *
     * <p>逻辑：
     * <ol>
     *   <li>查询 jng_file_asset 中 conversation_id 等于 conversationId 的全部记录，按 created_at 升序排列；</li>
     *   <li>收集所有不重复的 session_id，批量查询 jng_agent_session 获取对应 title；</li>
     *   <li>调用 TitleGenerateService 对标题做 LLM 提炼（不超过 30 字）作为文件夹名；</li>
     *   <li>按 sessionId 分组，同一会话的文件归入同一文件夹。</li>
     * </ol>
     *
     * @param conversationId 会话主键
     * @return key 为翻译后的会话标题（文件夹名），value 为该文件夹下所有文件信息列表
     */
    @GetMapping("/fileList")
    public Map<String, List<Map<String, Object>>> listConversationFileAssets(
            @RequestParam("conversationId") String conversationId) {
        if (StrUtil.isBlank(conversationId)) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }

        // 1. 查询该会话下所有文件资产，按创建时间升序
        List<JngFileAssetEntity> fileAssets = fileAssetMapper.selectList(
                new LambdaQueryWrapper<JngFileAssetEntity>()
                        .eq(JngFileAssetEntity::getConversationId, conversationId)
                        .orderByAsc(JngFileAssetEntity::getCreatedAt));

        // 2. 收集所有不重复的 sessionId，批量查询会话标题
        List<String> sessionIds = fileAssets.stream()
                .map(JngFileAssetEntity::getSessionId)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        Map<String, JngAgentSessionEntity> sessionIdToSessionMap = new LinkedHashMap<>();
        if (!sessionIds.isEmpty()) {
            List<JngAgentSessionEntity> sessions = agentSessionMapper.selectBatchIds(sessionIds);
            for (JngAgentSessionEntity session : sessions) {
                sessionIdToSessionMap.put(session.getId(), session);
            }
        }

        // 3. 按 sessionId 分组组装结果
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        // 缓存每个 sessionId 对应的文件夹标题，避免重复调用 LLM
        Map<String, String> sessionIdToFolderTitle = new LinkedHashMap<>();

        for (JngFileAssetEntity asset : fileAssets) {
            String sessionId = asset.getSessionId();
            JngAgentSessionEntity session = sessionIdToSessionMap.get(sessionId);
            if (!"supervisor".equals(sessionId)
                    && (session == null || !RecordStatus.SUCCEEDED.equals(session.getStatus()))) {
                continue;
            }

            // 首次遇到该 sessionId 时调用 LLM 提炼文件夹标题
            String folderTitle = sessionIdToFolderTitle.computeIfAbsent(
                    sessionId, id -> computeFolderTitle(id, sessionIdToSessionMap));

            // 构建单条文件信息
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", asset.getId());
            item.put("resourceType", asset.getResourceType());
            item.put("relativePath", asset.getRelativePath());
            item.put("mediaType", asset.getMediaType());
            item.put("sizeBytes", asset.getSizeBytes());
            item.put("fileUrl", asset.getFileUrl());
            item.put("createdAt", asset.getCreatedAt());

            result.computeIfAbsent(folderTitle, k -> new java.util.ArrayList<>()).add(item);
        }

        return result;
    }

    /**
     * 根据 sessionId 对应的原始标题，调用 LLM 提炼生成文件夹展示标题。
     * 若标题为空则回退为 "未命名任务"。
     */
    private String computeFolderTitle(String sessionId, Map<String, JngAgentSessionEntity> sessionMap) {
        JngAgentSessionEntity session = sessionMap.get(sessionId);
        if (session == null || StrUtil.isBlank(session.getTitle())) {
            return "未命名任务";
        }
        String generated = titleGenerateService.generateCompactFileName(session.getTitle());
        return StrUtil.isNotBlank(generated) ? generated : session.getTitle();
    }
}
