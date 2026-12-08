package com.hzbank.risk.newsagent.util;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * 平台统一业务主键生成器：采用 {@code {prefix}-{yyyyMMdd}-{12位随机hex}} 见名知意编码格式。
 *
 * <p>所有生成的 ID 长度均控制在 24~32 字符以内，完全兼容现有 TiDB 表 {@code varchar(36)} 主键/外键约束，
 * 同时满足 NAS 路径段安全校验正则 {@code [A-Za-z0-9][A-Za-z0-9._-]{0,127}}，便于日志与工作区快速排障。
 *
 * <p>示例：
 * <ul>
 *   <li>会话：{@code session-20261205-a1b2c3d4e5f6}</li>
 *   <li>对话：{@code conv-20261205-a1b2c3d4e5f6}</li>
 *   <li>运行：{@code run-20261205-a1b2c3d4e5f6}</li>
 *   <li>排查报告：{@code patrol-20261205-a1b2c3d4e5f6}</li>
 * </ul>
 */
public final class IdGenerator {

    private static final ZoneId BIZ_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();
    private static final int RANDOM_BYTES = 6; // 12 hex chars = 48 bits entropy per day

    private static final String PREFIX_CONVERSATION = "conv";
    private static final String PREFIX_CHAT_MESSAGE = "cmsg";
    private static final String PREFIX_AGENT_SESSION = "session";
    private static final String PREFIX_AGENT_MESSAGE = "amsg";
    private static final String PREFIX_AGENT_RUN = "run";
    private static final String PREFIX_RUN_EVENT = "evt";
    private static final String PREFIX_STAGE_RESULT = "stage";
    private static final String PREFIX_HUMAN_INTERACTION = "hitl";
    private static final String PREFIX_FILE_ASSET = "file";
    private static final String PREFIX_ARTIFACT = "art";
    private static final String PREFIX_PATROL_UID = "patrol";
    private static final String PREFIX_AGENT = "agent";
    private static final String PREFIX_SKILL = "skill";
    private static final String PREFIX_SKILL_VERSION = "sver";
    private static final String PREFIX_SKILL_ASSET = "sast";
    private static final String PREFIX_SKILL_MCP_REQ = "sreq";
    private static final String PREFIX_MCP_SERVER = "mcp";
    private static final String PREFIX_BINDING = "bind";
    private static final String PREFIX_SANDBOX_SESSION = "sbox";
    private static final String PREFIX_ROUTING_CONFIG = "route";
    private static final String PREFIX_SKILL_BUILDER_SESSION = "sb";
    private static final String PREFIX_SKILL_BUILDER_MESSAGE = "sbmsg";
    private static final String PREFIX_SKILL_BUILDER_ASSET = "sbast";

    private IdGenerator() {}

    /**
     * 按统一规则生成见名知意业务 ID：{@code {prefix}-{yyyyMMdd}-{12位随机hex}}（总长不超过 36 字符）。
     *
     * @param prefix 小写业务前缀（1~12 位字母/数字）
     * @return 格式化后的唯一业务 ID
     */
    public static String generate(String prefix) {
        if (prefix == null || prefix.isBlank() || prefix.length() > 12) {
            throw new IllegalArgumentException("prefix 长度必须在 1~12 之间");
        }
        byte[] bytes = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(bytes);
        String datePart = LocalDate.now(BIZ_ZONE).format(DATE_FMT);
        return prefix.toLowerCase() + "-" + datePart + "-" + HEX.formatHex(bytes);
    }

    /** jng_chat_conversation 对话主键（{@code conv-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String conversationId() {
        return generate(PREFIX_CONVERSATION);
    }

    /** jng_chat_message 对话消息主键（{@code cmsg-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String chatMessageId() {
        return generate(PREFIX_CHAT_MESSAGE);
    }

    /** jng_agent_session 智能体任务会话主键（{@code session-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String agentSessionId() {
        return generate(PREFIX_AGENT_SESSION);
    }

    /** jng_agent_message 智能体消息主键（{@code amsg-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String agentMessageId() {
        return generate(PREFIX_AGENT_MESSAGE);
    }

    /** jng_agent_run 单次执行主键（{@code run-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String agentRunId() {
        return generate(PREFIX_AGENT_RUN);
    }

    /** jng_agent_run_event 运行事件主键（{@code evt-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String runEventId() {
        return generate(PREFIX_RUN_EVENT);
    }

    /** jng_agent_stage_result 阶段产物主键（{@code stage-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String stageResultId() {
        return generate(PREFIX_STAGE_RESULT);
    }

    /** jng_human_interaction 人工检查点主键（{@code hitl-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String humanInteractionId() {
        return generate(PREFIX_HUMAN_INTERACTION);
    }

    /** jng_file_asset 文件资产主键（{@code file-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String fileAssetId() {
        return generate(PREFIX_FILE_ASSET);
    }

    /** NAS 受控归档产物目录 ID（{@code art-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String artifactId() {
        return generate(PREFIX_ARTIFACT);
    }

    /** bsg_news_patrol_report / customers 批次唯一标识（{@code patrol-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String patrolUid() {
        return generate(PREFIX_PATROL_UID);
    }

    /** pmg_agent 智能体主键（{@code agent-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String agentId() {
        return generate(PREFIX_AGENT);
    }

    /** pmg_skill 技能主键（{@code skill-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillId() {
        return generate(PREFIX_SKILL);
    }

    /** pmg_skill_version 技能版本主键（{@code sver-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillVersionId() {
        return generate(PREFIX_SKILL_VERSION);
    }

    /** pmg_skill_asset 技能附件资产主键（{@code sast-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillAssetId() {
        return generate(PREFIX_SKILL_ASSET);
    }

    /** pmg_skill_mcp_requirement 技能 MCP 依赖主键（{@code sreq-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillMcpReqId() {
        return generate(PREFIX_SKILL_MCP_REQ);
    }

    /** pmg_mcp_server MCP 服务主键（{@code mcp-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String mcpServerId() {
        return generate(PREFIX_MCP_SERVER);
    }

    /** 绑定关系主键（{@code bind-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String bindingId() {
        return generate(PREFIX_BINDING);
    }

    /** OpenSandbox 沙箱会话主键（{@code sbox-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String sandboxSessionId() {
        return generate(PREFIX_SANDBOX_SESSION);
    }

    /** pmg_agent_routing_config 路由配置主键（{@code route-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String routingConfigId() {
        return generate(PREFIX_ROUTING_CONFIG);
    }

    /** jng_skill_builder_session 构建会话主键（{@code sb-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillBuilderSessionId() {
        return generate(PREFIX_SKILL_BUILDER_SESSION);
    }

    /** jng_skill_builder_message 构建消息主键（{@code sbmsg-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillBuilderMessageId() {
        return generate(PREFIX_SKILL_BUILDER_MESSAGE);
    }

    /** jng_skill_builder_asset 构建附件主键（{@code sbast-yyyyMMdd-xxxxxxxxxxxx}）。 */
    public static String skillBuilderAssetId() {
        return generate(PREFIX_SKILL_BUILDER_ASSET);
    }
}
