package com.hzbank.risk.newsagent.util;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证 {@link IdGenerator} 生成的所有业务主键均见名知意、长度满足 varchar(36) 且符合路径安全字符集。 */
class IdGeneratorTest {

    private static final Pattern SAFE_ID_PATTERN =
            Pattern.compile("^[a-z0-9]+-\\d{8}-[0-9a-f]{12}$");

    @Test
    void generatesDescriptiveIdsWithinVarchar36Limit() {
        Map<String, String> generated =
                Map.ofEntries(
                        Map.entry("conv", IdGenerator.conversationId()),
                        Map.entry("cmsg", IdGenerator.chatMessageId()),
                        Map.entry("session", IdGenerator.agentSessionId()),
                        Map.entry("amsg", IdGenerator.agentMessageId()),
                        Map.entry("run", IdGenerator.agentRunId()),
                        Map.entry("evt", IdGenerator.runEventId()),
                        Map.entry("stage", IdGenerator.stageResultId()),
                        Map.entry("hitl", IdGenerator.humanInteractionId()),
                        Map.entry("file", IdGenerator.fileAssetId()),
                        Map.entry("art", IdGenerator.artifactId()),
                        Map.entry("patrol", IdGenerator.patrolUid()),
                        Map.entry("agent", IdGenerator.agentId()),
                        Map.entry("skill", IdGenerator.skillId()),
                        Map.entry("sver", IdGenerator.skillVersionId()),
                        Map.entry("sast", IdGenerator.skillAssetId()),
                        Map.entry("sreq", IdGenerator.skillMcpReqId()),
                        Map.entry("mcp", IdGenerator.mcpServerId()),
                        Map.entry("bind", IdGenerator.bindingId()),
                        Map.entry("sbox", IdGenerator.sandboxSessionId()),
                        Map.entry("route", IdGenerator.routingConfigId()),
                        Map.entry("sb", IdGenerator.skillBuilderSessionId()),
                        Map.entry("sbmsg", IdGenerator.skillBuilderMessageId()),
                        Map.entry("sbast", IdGenerator.skillBuilderAssetId()));

        for (Map.Entry<String, String> entry : generated.entrySet()) {
            String prefix = entry.getKey();
            String id = entry.getValue();
            assertTrue(id.startsWith(prefix + "-"), "ID 应以业务前缀开头: " + id);
            assertTrue(id.length() <= 36, "ID 长度不能超过 varchar(36): " + id);
            assertTrue(SAFE_ID_PATTERN.matcher(id).matches(), "ID 格式不合法: " + id);
        }
    }
}
