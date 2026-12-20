package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.hzbank.risk.newsagent.entity.platform.JngAgentSessionEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentSessionMapper;
import com.hzbank.risk.newsagent.service.common.persistent.OperNameLookup;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PatrolPusherResolverTest {

    private final JngAgentSessionMapper sessions = mock(JngAgentSessionMapper.class);
    private final OperNameLookup operators = mock(OperNameLookup.class);
    private final PatrolPusherResolver resolver = new PatrolPusherResolver(sessions, Optional.of(operators));

    @Test
    void resolvesSessionOwnerName() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), JngAgentSessionEntity.class);
        JngAgentSessionEntity session = new JngAgentSessionEntity();
        session.setOperNo(" op01 ");
        when(sessions.selectOne(any())).thenReturn(session);
        when(operators.findOperNameByOperNo("op01")).thenReturn(" 张晓宁 ");
        assertEquals("张晓宁", resolver.resolveBySessionId("s1"));
    }

    @Test
    void usesOperatorNumberWhenNameLookupFailsOrIsUnavailable() {
        when(operators.findOperNameByOperNo("op02")).thenThrow(new IllegalStateException("timeout"));
        when(operators.findOperNameByOperNo("op03")).thenReturn(" ");
        assertEquals("op02", resolver.resolveByOperNo(" op02 "));
        assertEquals("op03", resolver.resolveByOperNo("op03"));
        assertEquals("op04", resolver.resolveByOperNo("op04"));
        assertEquals("op05", new PatrolPusherResolver(sessions, Optional.empty()).resolveByOperNo("op05"));
    }

    @Test
    void skipsPlaceholderOperatorsAndHonorsConfiguredFallback() {
        assertEquals("-", resolver.resolveByOperNo("default"));
        assertEquals("-", resolver.resolveByOperNo(null));
        assertEquals("-", resolver.resolveByOperNo("  "));
        ReflectionTestUtils.setField(resolver, "defaultPusher", " 风险部 ");
        assertEquals("风险部", resolver.resolveByOperNo(" DEFAULT "));
        assertEquals("风险部", resolver.resolveBySessionId(null));
        verifyNoInteractions(operators, sessions);
    }
}
