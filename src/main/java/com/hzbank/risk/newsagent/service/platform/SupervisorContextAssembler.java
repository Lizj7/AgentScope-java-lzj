package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.common.platform.constant.MessageRoles;
import com.hzbank.risk.newsagent.common.platform.constant.RecordStatus;
import com.hzbank.risk.newsagent.config.platform.SupervisorProperties;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngTaskArtifactEntity;
import com.hzbank.risk.newsagent.entity.platform.PmgAgentEntity;
import com.hzbank.risk.newsagent.mapper.platform.PmgAgentMapper;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository;
import com.hzbank.risk.newsagent.repository.platform.ChatRepository.Message;
import com.hzbank.risk.newsagent.repository.platform.SupervisorTaskRepository;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 主智能体上下文装配器：动态汇总可调度子智能体目录、当前对话实时任务看板快照与近期对话历史。
 */
@Service
@RequiredArgsConstructor
public class SupervisorContextAssembler {

    /** 当未显式配置 allowed-subagents 时，默认排除纯通用问答类 Agent，避免主智能体自我套娃派发。 */
    private static final Set<String> EXCLUDED_GENERAL_AGENT_NAMES =
            Set.of("通用Agent", "ext-general-agent", "general-agent");

    private final SupervisorProperties properties;
    private final SupervisorPromptService supervisorPromptService;
    private final PmgAgentMapper agentMapper;
    private final SupervisorTaskRepository supervisorTaskRepository;
    private final ChatRepository chatRepository;

    /** 查询当前允许主智能体派发的子智能体列表。 */
    public List<PmgAgentEntity> listDispatchableSubagents() {
        List<PmgAgentEntity> allActive =
                agentMapper.selectList(
                        new LambdaQueryWrapper<PmgAgentEntity>()
                                .eq(PmgAgentEntity::getStatus, RecordStatus.ACTIVE)
                                .orderByAsc(PmgAgentEntity::getName));
        List<String> whitelist = properties.getAllowedSubagents();
        if (whitelist != null && !whitelist.isEmpty()) {
            Set<String> allowed =
                    whitelist.stream()
                            .filter(s -> s != null && !s.isBlank())
                            .map(String::trim)
                            .collect(Collectors.toSet());
            return allActive.stream()
                    .filter(a -> allowed.contains(a.getId()) || allowed.contains(a.getName()))
                    .toList();
        }
        return allActive.stream()
                .filter(a -> a.getName() == null || !EXCLUDED_GENERAL_AGENT_NAMES.contains(a.getName().trim()))
                .toList();
    }

    /** 构造主智能体系统提示词（数据库动态模板 + 实时子智能体清单 + 实时任务看板快照）。 */
    public String buildSystemPrompt(String conversationId, List<PmgAgentEntity> subagents) {
        String today = LocalDate.now().toString();
        String subagentsBlock = buildSubagentsSection(subagents);
        String taskBoardBlock = buildTaskBoardSnapshot(conversationId, subagents);

        String basePrompt = supervisorPromptService.loadBaseSystemPrompt();
        boolean hasDatePlaceholder = basePrompt.contains("{{current_date}}");
        boolean hasSubagentsPlaceholder = basePrompt.contains("{{subagents}}");
        boolean hasTaskBoardPlaceholder = basePrompt.contains("{{task_board}}");

        String rendered =
                basePrompt
                        .replace("{{current_date}}", today)
                        .replace("{{subagents}}", subagentsBlock)
                        .replace("{{task_board}}", taskBoardBlock);

        StringBuilder sb = new StringBuilder(rendered.length() + 1024);
        sb.append(rendered);
        if (!hasDatePlaceholder) {
            sb.append("\n\n当前系统日期：").append(today).append("（涉及精确时间请调用 `get_current_time`）。");
        }
        if (!hasSubagentsPlaceholder) {
            sb.append("\n\n## 可调度的专职子智能体清单\n").append(subagentsBlock);
        }
        if (!hasTaskBoardPlaceholder) {
            sb.append("\n\n## 当前对话实时子任务看板（系统自动注入）\n").append(taskBoardBlock);
        }
        return sb.toString();
    }

    /** 构造可调度专职子智能体列表文本块（由 pmg_agent 动态查询生成）。 */
    private String buildSubagentsSection(List<PmgAgentEntity> subagents) {
        if (subagents == null || subagents.isEmpty()) {
            return "- （当前暂无可调度的专职子智能体）\n";
        }
        StringBuilder sb = new StringBuilder();
        for (PmgAgentEntity agent : subagents) {
            sb.append("- **")
                    .append(agent.getName())
                    .append("** (`agent_id`: `")
                    .append(agent.getId())
                    .append("`): ")
                    .append(
                            agent.getDescription() == null || agent.getDescription().isBlank()
                                    ? "专职分析子智能体"
                                    : agent.getDescription().trim())
                    .append('\n');
        }
        return sb.toString();
    }

    /** 构造当前对话的子任务实时看板文本快照（用于零额外工具调用即可感知活跃/排队/已完成任务）。 */
    public String buildTaskBoardSnapshot(String conversationId, List<PmgAgentEntity> subagents) {
        List<JngAgentSessionEntity> sessions = supervisorTaskRepository.listSessionsByConversation(conversationId);
        if (sessions.isEmpty()) {
            return "（当前对话尚未派发任何子智能体任务）\n";
        }
        Map<String, String> agentNameMap = new LinkedHashMap<>();
        for (PmgAgentEntity a : subagents) {
            agentNameMap.put(a.getId(), a.getName());
        }
        List<JngTaskArtifactEntity> allArtifacts = supervisorTaskRepository.listArtifactsByConversation(conversationId);
        Map<String, List<JngTaskArtifactEntity>> artByTask = new LinkedHashMap<>();
        for (JngTaskArtifactEntity art : allArtifacts) {
            artByTask.computeIfAbsent(art.getTaskSessionId(), k -> new ArrayList<>()).add(art);
        }

        StringBuilder sb = new StringBuilder();
        for (JngAgentSessionEntity s : sessions) {
            String agentName = agentNameMap.getOrDefault(s.getAgentId(), s.getAgentId());
            sb.append("- `").append(s.getId()).append("` | ")
                    .append(agentName).append(" | ")
                    .append(s.getTitle() == null ? "未命名任务" : s.getTitle())
                    .append(" | 状态: **").append(s.getStatus()).append("**");
            if (RecordStatus.QUEUED.equals(s.getStatus())) {
                int pos = supervisorTaskRepository.computeQueuePosition(s.getId());
                sb.append(" (排队第 ").append(pos).append(" 位)");
            }
            if (s.getCurrentStage() != null && !s.getCurrentStage().isBlank()) {
                sb.append(" | 当前阶段: `").append(s.getCurrentStage()).append('`');
            }
            List<JngTaskArtifactEntity> arts = artByTask.getOrDefault(s.getId(), List.of());
            if (!arts.isEmpty()) {
                String artSummary =
                        arts.stream()
                                .map(a -> a.getFileName() + " (`artifact:" + a.getId() + "`)")
                                .collect(Collectors.joining(", "));
                sb.append(" | 归档产物: ").append(artSummary);
            }
            sb.append('\n');
        }
        List<JngTaskArtifactEntity> supDocs = artByTask.getOrDefault("supervisor", List.of());
        if (!supDocs.isEmpty()) {
            sb.append("- 主智能体已撰写文档: ")
                    .append(
                            supDocs.stream()
                                    .map(a -> "supervisor/" + a.getFileName() + " (`artifact:" + a.getId() + "`)")
                                    .collect(Collectors.joining(", ")))
                    .append('\n');
        }
        return sb.toString();
    }

    /** 构造发送给主智能体的多轮消息列表（历史窗口 + 当前用户消息）。 */
    public List<Msg> buildInputMessages(
            String conversationId, String currentRequestId, String currentUserContent) {
        List<Message> allHistory = chatRepository.listChatMsgByConversationId(conversationId);
        List<Message> validHistory =
                allHistory.stream()
                        .filter(m -> !currentRequestId.equals(m.requestId()))
                        .filter(
                                m ->
                                        RecordStatus.SUCCEEDED.equals(m.status())
                                                || (MessageRoles.USER.equals(m.role())
                                                        && m.content() != null
                                                        && !m.content().isBlank()))
                        .toList();
        int window = Math.max(2, properties.getHistoryWindowMessages());
        int start = Math.max(0, validHistory.size() - window);

        List<Msg> messages = new ArrayList<>();
        for (int i = start; i < validHistory.size(); i++) {
            Message m = validHistory.get(i);
            String content = m.content() == null ? "" : m.content().trim();
            if (content.isEmpty()) {
                continue;
            }
            // 对过长的历史助手消息做轻量截断，避免挤占主智能体窗口
            if (content.length() > 3000) {
                content = content.substring(0, 3000) + "\n...[历史内容过长已截断，完整产物可通过 workspace_read_file 读取]";
            }
            MsgRole role = MessageRoles.USER.equals(m.role()) ? MsgRole.USER : MsgRole.ASSISTANT;
            messages.add(
                    Msg.builder()
                            .role(role)
                            .name(MessageRoles.USER.equals(m.role()) ? "user" : "supervisor")
                            .textContent(content)
                            .build());
        }
        messages.add(
                Msg.builder()
                        .role(MsgRole.USER)
                        .name("user")
                        .textContent(currentUserContent)
                        .build());
        return messages;
    }
}
