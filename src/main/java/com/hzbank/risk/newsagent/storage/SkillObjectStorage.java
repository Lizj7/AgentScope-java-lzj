package com.hzbank.risk.newsagent.storage;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillMarkdownSupport;
import com.hzbank.risk.newsagent.service.skillbuilder.SkillResourceSupport;

import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** NAS 资源读取器：按绝对路径读取 Skill 资产字节并做 SHA-256 防篡改校验。 */
@Slf4j
public class SkillObjectStorage {

    /** 解析资源或业务标识对应的内容。 */
    public String resolve(String inlineContent, String objectKey, String checksum) {
        return SkillResourceSupport.utf8(readBytes(inlineContent, objectKey, checksum));
    }

    /** 读取并校验目标资源内容。 */
    public byte[] readBytes(String inlineContent, String objectKey, String checksum) {
        if (objectKey == null || objectKey.isBlank()) {
            return inlineContent.getBytes(StandardCharsets.UTF_8);
        }
        // NAS 绝对路径：直接读盘；否则回退内联内容
        if (isNasPath(objectKey)) {
            return readFromNas(objectKey, checksum);
        }
        log.info("非NAS绝对路径，回退内联内容:{}", objectKey);
        return inlineContent.getBytes(StandardCharsets.UTF_8);
    }

    /** 判断 objectKey 是否为 NAS 绝对路径（以 / 开头的文件系统路径）。 */
    private boolean isNasPath(String objectKey) {
        return objectKey.startsWith("/");
    }

    /** 从 NAS 按绝对路径读取资源字节并做防篡改校验。 */
    private byte[] readFromNas(String objectKey, String checksum) {
        Path path = Path.of(objectKey);
        try {
            if (Files.size(path) > SkillResourceSupport.MAX_FILE_BYTES) {
                throw new IllegalStateException(ErrorMessages.SKILL_ATTACHMENT_CHECKSUM_MISMATCH);
            }
            byte[] bytes = Files.readAllBytes(path);
            if (!checksum.equals(SkillMarkdownSupport.sha256(bytes))) {
                throw new IllegalStateException(ErrorMessages.SKILL_ATTACHMENT_CHECKSUM_MISMATCH);
            }
            return bytes;
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to read skill asset from NAS: " + objectKey, exception);
        }
    }
}
