package com.hzbank.risk.newsagent.repository.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.entity.platform.JngChatMessageEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentStageResultMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageTaskMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngHumanInteractionMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngTaskArtifactMapper;
import com.hzbank.risk.newsagent.mapper.platform.support.JsonColumnMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证手动 @ 拉起任务的 conversation_id 写入与历史消息关联任务兜底合并。 */
class SupervisorTaskRepositoryTest {

    @Test
    void insertSessionPersistsConversationIdWhenProvided() {
        JngAgentSessionMapper sessionMapper = Mockito.mock(JngAgentSessionMapper.class);
        JngHumanInteractionMapper interactionMapper = Mockito.mock(JngHumanInteractionMapper.class);
        JngAgentMessageMapper messageMapper = Mockito.mock(JngAgentMessageMapper.class);
        JngAgentStageResultMapper stageResultMapper = Mockito.mock(JngAgentStageResultMapper.class);
        JngAgentRunEventMapper runEventMapper = Mockito.mock(JngAgentRunEventMapper.class);
        JngAgentRunMapper runMapper = Mockito.mock(JngAgentRunMapper.class);
        JsonColumnMapper jsonColumnMapper = Mockito.mock(JsonColumnMapper.class);
        when(jsonColumnMapper.toJson(any())).thenReturn("{}");

        SessionCommandRepository repository =
                new SessionCommandRepository(
                        sessionMapper,
                        interactionMapper,
                        messageMapper,
                        stageResultMapper,
                        runEventMapper,
                        runMapper,
                        jsonColumnMapper);

        repository.insertSession(
                "agent-news",
                "deepseek-flash",
                "恒大暴雷影响",
                "恒大暴雷影响",
                null,
                null,
                List.of(),
                Map.of(),
                "oper-1",
                "node-1",
                "conv-123");

        ArgumentCaptor<JngAgentSessionEntity> captor =
                ArgumentCaptor.forClass(JngAgentSessionEntity.class);
        verify(sessionMapper).insert(captor.capture());
        assertEquals("conv-123", captor.getValue().getConversationId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listSessionsByConversationMergesLegacyManualTasksFromChatMessages() {
        MapperBuilderAssistant assistant =
                new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, JngAgentSessionEntity.class);
        TableInfoHelper.initTableInfo(assistant, JngChatMessageEntity.class);

        JngAgentSessionMapper sessionMapper = Mockito.mock(JngAgentSessionMapper.class);
        JngChatMessageMapper chatMessageMapper = Mockito.mock(JngChatMessageMapper.class);
        JngChatMessageTaskMapper messageTaskMapper = Mockito.mock(JngChatMessageTaskMapper.class);
        JngTaskArtifactMapper artifactMapper = Mockito.mock(JngTaskArtifactMapper.class);

        LocalDateTime t1 = LocalDateTime.of(2026, 12, 6, 10, 58, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 6, 10, 59, 0);

        JngAgentSessionEntity dispatched = new JngAgentSessionEntity();
        dispatched.setId("session-dispatched");
        dispatched.setConversationId("conv-1");
        dispatched.setCreatedAt(t2);

        JngAgentSessionEntity legacyManual = new JngAgentSessionEntity();
        legacyManual.setId("session-manual");
        legacyManual.setConversationId(null);
        legacyManual.setCreatedAt(t1);

        JngChatMessageEntity msgManual = new JngChatMessageEntity();
        msgManual.setTaskSessionId("session-manual");
        JngChatMessageEntity msgDup = new JngChatMessageEntity();
        msgDup.setTaskSessionId("session-dispatched");

        when(sessionMapper.selectList(any(Wrapper.class))).thenReturn(List.of(dispatched));
        when(chatMessageMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(msgManual, msgDup));
        when(sessionMapper.selectBatchIds(anyCollection())).thenReturn(List.of(legacyManual));

        SupervisorTaskRepository repository =
                new SupervisorTaskRepository(
                        sessionMapper, chatMessageMapper, messageTaskMapper, artifactMapper);

        List<JngAgentSessionEntity> result = repository.listSessionsByConversation("conv-1");
        assertEquals(2, result.size());
        assertEquals("session-manual", result.get(0).getId());
        assertEquals("session-dispatched", result.get(1).getId());
    }
}
