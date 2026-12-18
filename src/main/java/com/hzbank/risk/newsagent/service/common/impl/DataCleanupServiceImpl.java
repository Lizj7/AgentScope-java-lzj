package com.hzbank.risk.newsagent.service.common.impl;

import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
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
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
            log.warn("NAS workspaces 目录不存在，跳过过期任务目录清理：{}", root);
            return 0;
        }

        Instant deadline = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        log.info("开始清理修改时间超过 {} 天的 NAS 过期任务目录，根目录：{}", retentionDays, root);
        AtomicLong fileCount = new AtomicLong(0);
        AtomicLong deletedTaskDirs = new AtomicLong(0);

        try (Stream<Path> walk = Files.walk(root)) {
            // 只处理 .../tasks/{taskId} 这一层目录（实际结构：{workspaceRoot}/{operNo}/{conversationId}/tasks/{taskId}）
            walk.filter(Files::isDirectory)
                .filter(dir -> {
                    Path parent = dir.getParent();
                    return parent != null && "tasks".equals(parent.getFileName().toString());
                })
                .forEach(taskDir -> {
                    try {
                        // 按任务目录自身最后修改时间判断是否过期（长期未被触碰即视为过期）
                        FileTime mtime = Files.getLastModifiedTime(taskDir);
                        if (mtime.toInstant().isBefore(deadline)) {
                            deleteRecursively(taskDir, fileCount);
                            deletedTaskDirs.incrementAndGet();
                            log.info("已删除过期任务目录：{}", taskDir);
                        }
                    } catch (IOException e) {
                        log.warn("读取或检查任务目录失败：{}", taskDir, e);
                    }
                });
        } catch (IOException e) {
            log.error("遍历 NAS 目录树异常，根目录：{}", root, e);
        }

        log.info("NAS 过期任务目录清理完成，删除 {} 个任务目录、{} 个文件", deletedTaskDirs.get(), fileCount.get());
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
