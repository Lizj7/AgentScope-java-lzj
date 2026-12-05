package com.hzbank.risk.newsagent.storage;

import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * NAS 文本文件原子写入器：先写同目录 tmp 文件，再 ATOMIC_MOVE 到目标路径，
 * 防止读者读到半截文件。NAS 部分实现不支持 ATOMIC_MOVE 时降级为普通 rename。
 */
@Slf4j
public final class NasTextWriter {

    /** 将 UTF-8 文本原子写入 targetPath；父目录不存在则创建。返回最终 Path。 */
    public Path writeAtomic(Path targetPath, String content) throws Exception {
        return writeAtomicBytes(targetPath, content.getBytes(StandardCharsets.UTF_8));
    }

    /** 将二进制内容（如 PDF 报告）原子写入 targetPath；父目录不存在则创建。返回最终 Path。 */
    public Path writeAtomicBytes(Path targetPath, byte[] bytes) throws Exception {
        Files.createDirectories(targetPath.getParent());
        // 同目录 tmp 文件，保证 rename 在同一文件系统内完成（跨设备 rename 会失败）
        Path tmp =
                targetPath.resolveSibling(
                        targetPath.getFileName() + ".tmp-" + System.nanoTime());
        try {
            Files.write(
                    tmp,
                    bytes,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);
            try {
                Files.move(
                        tmp,
                        targetPath,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                // NAS 部分实现不支持 ATOMIC_MOVE，降级为普通 rename（仍有 REPLACE_EXISTING 覆盖语义）
                log.warn("[NAS-WRITE] ATOMIC_MOVE unsupported, fallback to plain rename: {}", targetPath);
                Files.move(tmp, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return targetPath;
        } finally {
            // move 成功后 tmp 已不存在，deleteIfExists 幂等；move 失败时清理残留 tmp
            Files.deleteIfExists(tmp);
        }
    }
}
