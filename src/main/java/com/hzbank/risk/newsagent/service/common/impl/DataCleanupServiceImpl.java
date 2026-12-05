package com.hzbank.risk.newsagent.service.common.impl;

import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.service.common.persistent.DataCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/** 数据清理服务实现。 */
@Slf4j
@Service("dataCleanupService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class DataCleanupServiceImpl implements DataCleanupService {

    /** 每批查询的过期会话数，控制单次 DELETE 的数据量以避免 TiDB 内存超限。 */
    private static final int BATCH_SIZE = 100;

    private final JngAgentRunEventMapper jngAgentRunEventMapper;
    private final JngAgentSessionMapper jngAgentSessionMapper;
    private final PlatformProperties platformProperties;

    /** NAS 工作区根目录，复用 nas.readWirte。 */
    @Value("${nas.readWirte}")
    private String workspaceRoot;

    @Override
    public int agentRunEventCleanup() {
        int retentionDays = platformProperties.getDataCleanupRetentionDays();
        log.info("开始分批清理超过 {} 天的智能体运行事件，每批 {} 个会话", retentionDays, BATCH_SIZE);
        int totalDeleted = 0;
        int batchNo = 0;
        int offset = 0;

        while (true) {
            // offset 分页：查一批过期 session_id（ORDER BY id + LIMIT offset, batchSize）
            List<String> sessionIds = jngAgentRunEventMapper.selectExpiredSessionIds(offset, BATCH_SIZE, retentionDays);
            if (sessionIds == null || sessionIds.isEmpty()) {
                break;
            }

            batchNo++;
            int deleted = jngAgentRunEventMapper.deleteBySessionIds(sessionIds);
            totalDeleted += deleted;
            offset += sessionIds.size();
            log.info("第 {} 批：{} 个会话，删除 {} 条事件记录", batchNo, sessionIds.size(), deleted);
        }

        log.info("智能体运行事件清理完成，共 {} 批，删除 {} 条记录", batchNo, totalDeleted);
        return totalDeleted;
    }

    @Override
    public int agentNasTmpCleanup() {
        int retentionDays = platformProperties.getDataCleanupRetentionDays();
        Path root = Path.of(workspaceRoot).toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            log.warn("NAS workspaces 目录不存在，跳过过期工作区清理：{}", root);
            return 0;
        }

        log.info("开始清理超过 {} 天的 NAS 过期任务临时目录（tmp/work/skills），根目录：{}", retentionDays, root);
        AtomicLong fileCount = new AtomicLong(0);
        int batchNo = 0;
        int offset = 0;

        while (true) {
            // offset 分页：查一批过期 session_id（ORDER BY id + LIMIT offset, batchSize）
            List<String> sessionIds = jngAgentSessionMapper.selectExpiredSessionIds(offset, BATCH_SIZE, retentionDays);
            if (sessionIds == null || sessionIds.isEmpty()) {
                break;
            }

            batchNo++;
            Set<String> sessionIdSet = new HashSet<>(sessionIds);

            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(Files::isDirectory)
                    .filter(dir -> {
                        if (dir.getFileName() == null) {
                            return false;
                        }
                        String name = dir.getFileName().toString();
                        return "tmp".equals(name) || "work".equals(name) || "skills".equals(name);
                    })
                    .forEach(subDir -> {
                        // 路径结构：.../tasks/{sessionId}/{tmp|work|skills}
                        Path sessionDir = subDir.getParent();
                        Path tasksDir = sessionDir == null ? null : sessionDir.getParent();
                        if (tasksDir == null || !tasksDir.getFileName().toString().equals("tasks")) {
                            return;
                        }
                        String sessionId = sessionDir.getFileName().toString();
                        if (sessionIdSet.contains(sessionId)) {
                            deleteRecursively(subDir, fileCount);
                        }
                    });
            } catch (IOException e) {
                log.error("遍历 NAS 目录树异常，根目录：{}", root, e);
                return (int) fileCount.get();
            }

            offset += sessionIds.size();
            log.info("第 {} 批：{} 个会话，累计删除 {} 个文件", batchNo, sessionIds.size(), fileCount.get());
        }

        log.info("NAS tmp 文件清理完成，共 {} 批，删除 {} 个文件", batchNo, fileCount.get());
        return (int) fileCount.get();
    }

    /** 递归删除目录下所有文件和子目录（后序遍历），计数到 fileCount。 */
    private void deleteRecursively(Path dir, AtomicLong fileCount) {
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    fileCount.incrementAndGet();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path d, IOException exc) throws IOException {
                    if (exc != null) {
                        throw exc;
                    }
                    Files.delete(d);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            log.warn("删除目录失败：{}", dir, e);
        }
    }
}
