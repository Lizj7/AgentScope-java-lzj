package com.hzbank.risk.newsagent.service.platform;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.hzbank.risk.newsagent.entity.platform.JngAgentRunEventEntity;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunEventMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionTimelineEventsTest {

    private static final List<String> TYPES = List.of("THINKING_BLOCK_DELTA", "TEXT_BLOCK_DELTA",
            "ASYNC_SERVICE_PROGRESS", "FINAL_MESSAGE", "RUN_ERROR");
    private SqlSession sql;
    private JngAgentRunEventMapper events;

    @BeforeEach
    void setUp() throws Exception {
        var source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL");
        var config = new MybatisConfiguration();
        config.setEnvironment(new Environment("test", new JdbcTransactionFactory(), source));
        String path = "mapper/platform/JngAgentRunEventMapper.xml";
        try (var xml = getClass().getClassLoader().getResourceAsStream(path)) {
            new XMLMapperBuilder(xml, config, path, config.getSqlFragments()).parse();
        }
        sql = new MybatisSqlSessionFactoryBuilder().build(config).openSession();
        events = sql.getMapper(JngAgentRunEventMapper.class);
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("""
                    CREATE TABLE jng_agent_run(id varchar PRIMARY KEY, session_id varchar, run_type varchar,
                        status varchar, created_at int);
                    CREATE TABLE jng_agent_run_event(id varchar PRIMARY KEY, run_id varchar, sequence_no int,
                        event_type varchar, payload_json varchar DEFAULT '{}', created_at timestamp DEFAULT NOW());
                    CREATE TABLE jng_agent_stage_result(session_id varchar, run_id varchar);
                    INSERT INTO jng_agent_run VALUES
                        ('z','async','workflow','waiting_async_job',1),
                        ('a','async','async_job_resume','succeeded',2),
                        ('b','human','workflow','waiting_human',1),
                        ('c','human','workflow_resume','running',1),
                        ('d','retry','workflow','failed',1),
                        ('e','retry','workflow_recovery','failed',2),
                        ('f','retry','workflow_recovery','succeeded',3),
                        ('g','error','workflow','waiting_async_job',1),
                        ('h','error','async_job_resume','failed',2),
                        ('i','error','workflow_recovery','failed',2);
                    INSERT INTO jng_agent_stage_result VALUES ('retry','d'), ('other','e');
                    INSERT INTO jng_agent_run_event(id,run_id,sequence_no,event_type) VALUES
                        ('resume','a',1,'THINKING_BLOCK_DELTA'), ('progress','z',3,'ASYNC_SERVICE_PROGRESS'),
                        ('noise','z',1,'TOOL_CALL_DELTA'), ('begin','z',2,'THINKING_BLOCK_DELTA'),
                        ('ask','b',1,'TEXT_BLOCK_DELTA'), ('answer','c',1,'THINKING_BLOCK_DELTA'),
                        ('prior','d',1,'THINKING_BLOCK_DELTA'), ('discard','e',1,'RUN_ERROR'),
                        ('recovered','f',1,'TEXT_BLOCK_DELTA'), ('waiting','g',1,'ASYNC_SERVICE_PROGRESS'),
                        ('abandoned','h',1,'RUN_ERROR'), ('latest','i',2,'RUN_ERROR');
                    """);
        }
    }

    @AfterEach
    void closeSession() {
        sql.close();
    }

    @Test
    void preservesAsyncAndHumanHistoryInRunThenSequenceOrder() {
        assertEquals(List.of("begin", "progress", "resume"), ids("async", TYPES, 50));
        assertEquals(List.of("ask", "answer"), ids("human", TYPES, 50));
    }

    @Test
    void retainsProductivePredecessorsAndLatestFailureOnly() {
        assertEquals(List.of("prior", "recovered"), ids("retry", TYPES, 50));
        assertEquals(List.of("waiting", "latest"), ids("error", TYPES, 50));
    }

    @Test
    void filtersBeforeApplyingLimit() {
        assertEquals(List.of("progress", "resume"), ids("async", TYPES, 2));
        assertEquals(List.of("begin", "resume"), ids("async", List.of("THINKING_BLOCK_DELTA"), 2));
        assertEquals(List.of(), ids("async", List.of(), 2));
    }

    @Test
    void retainsNewestEventsIncludingTerminalMessageAndFailureInAscendingOrder() throws Exception {
        try (var statement = sql.getConnection().createStatement()) {
            statement.execute("""
                    INSERT INTO jng_agent_run_event(id,run_id,sequence_no,event_type) VALUES
                        ('final','a',3,'FINAL_MESSAGE'), ('text','a',2,'TEXT_BLOCK_DELTA'),
                        ('ignored','a',4,'TOOL_CALL_DELTA'), ('retrying','i',1,'THINKING_BLOCK_DELTA');
                    """);
        }
        assertEquals(List.of("progress", "resume", "text", "final"), ids("async", TYPES, 4));
        assertEquals(List.of("text", "final"), ids("async", TYPES, 2));
        assertEquals(List.of("retrying", "latest"), ids("error", TYPES, 2));
        assertEquals(List.of("latest"), ids("error", TYPES, 1));
    }

    private List<String> ids(String session, List<String> types, int limit) {
        return events.loadSessionTimelineEvents(session, types, limit).stream()
                .map(JngAgentRunEventEntity::getId).toList();
    }
}
