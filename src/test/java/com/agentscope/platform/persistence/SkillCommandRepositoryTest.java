package com.agentscope.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentscope.platform.dto.SkillRequests.SkillCreateRequest;
import com.agentscope.platform.dto.SkillRequests.SkillVersionCreateRequest;
import com.agentscope.platform.persistence.mapper.JngAgentSessionMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentMcpBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgAgentSkillBindingMapper;
import com.agentscope.platform.persistence.mapper.PmgMcpServerMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillAssetMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillMcpRequirementMapper;
import com.agentscope.platform.persistence.mapper.PmgSkillVersionMapper;
import com.agentscope.platform.persistence.repository.AgentCommandRepository;
import com.agentscope.platform.persistence.repository.RuntimeConfigurationRepository;
import com.agentscope.platform.persistence.repository.SkillCommandRepository;
import com.agentscope.platform.persistence.repository.SkillQueryRepository;
import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.agentscope.platform.support.MybatisTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.sql.DataSource;

class SkillCommandRepositoryTest {

    private JdbcTemplate jdbcTemplate;

    private SkillCommandRepository repository;

    private TransactionTemplate transactionTemplate;

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:skill-command;MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbcTemplate = new JdbcTemplate(dataSource);
        createSchema();
        repository = repository(dataSource);
        transactionTemplate = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        executor = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
        jdbcTemplate.execute("DROP ALL OBJECTS");
    }

    @Test
    void shouldNeverModifyAnExistingVersionWhenPublishingANewOne() {
        String skillId =
                transactionTemplate.execute(
                        status -> repository.insertSkill(skillRequest(true), List.of()));
        String originalVersionId = latestVersionId(skillId);
        jdbcTemplate.update(
                """
                INSERT INTO pmg_skill_asset (
                    id, skill_version_id, resource_type, relative_path, content,
                    media_type, size_bytes, checksum
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                "asset-1",
                originalVersionId,
                "reference",
                "references/rules.md",
                "immutable rules",
                "text/markdown",
                15,
                "checksum");

        String draftVersionId =
                transactionTemplate.execute(
                        status -> {
                            SkillCommandRepository.SkillIdentity skill =
                                    repository.lockSkill(skillId).orElseThrow();
                            return repository.insertVersion(
                                    skill,
                                    new SkillVersionCreateRequest("draft-v2", "draft", false, null),
                                    List.of());
                        });

        assertThat(latestVersionId(skillId)).isEqualTo(originalVersionId);
        assertThat(versionValue(originalVersionId, "markdown")).isEqualTo("initial-v1");
        assertThat(versionValue(originalVersionId, "status")).isEqualTo("published");
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT content FROM pmg_skill_asset WHERE skill_version_id = ?",
                                String.class,
                                draftVersionId))
                .isEqualTo("immutable rules");

        String publishedVersionId =
                transactionTemplate.execute(
                        status -> {
                            SkillCommandRepository.SkillIdentity skill =
                                    repository.lockSkill(skillId).orElseThrow();
                            return repository.insertVersion(
                                    skill,
                                    new SkillVersionCreateRequest(
                                            "published-v3", "publish", true, null),
                                    List.of());
                        });

        assertThat(latestVersionId(skillId)).isEqualTo(publishedVersionId);
        assertThat(versionValue(originalVersionId, "markdown")).isEqualTo("initial-v1");
        assertThat(versionValue(originalVersionId, "status")).isEqualTo("published");
    }

    @Test
    void shouldSerializeConcurrentVersionNumbersWithARowLock() throws Exception {
        String skillId =
                transactionTemplate.execute(
                        status -> repository.insertSkill(skillRequest(false), List.of()));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<String> first =
                executor.submit(
                        () -> createConcurrentVersion(skillId, "concurrent-a", ready, start));
        Future<String> second =
                executor.submit(
                        () -> createConcurrentVersion(skillId, "concurrent-b", ready, start));
        ready.await();
        start.countDown();

        assertThat(List.of(first.get(), second.get())).doesNotHaveDuplicates();
        assertThat(
                        jdbcTemplate.queryForList(
                                "SELECT version_no FROM pmg_skill_version ORDER BY version_no",
                                Integer.class))
                .containsExactly(1, 2, 3);
    }

    @Test
    void shouldDeleteLatestVersionWithoutLosingHistoryOrReusingVersionNumbers() {
        String skillId =
                transactionTemplate.execute(
                        status -> repository.insertSkill(skillRequest(true), List.of()));
        String original = latestVersionId(skillId);
        String latest =
                transactionTemplate.execute(
                        status ->
                                repository.insertVersion(
                                        repository.lockSkill(skillId).orElseThrow(),
                                        new SkillVersionCreateRequest("second", "", true, null),
                                        List.of()));
        var deletions = new com.agentscope.platform.service.SkillDeletionService(repository);
        transactionTemplate.executeWithoutResult(
                status -> deletions.deleteVersion(skillId, latest));
        assertThat(latestVersionId(skillId)).isEqualTo(original);
        assertThat(versionValue(latest, "markdown")).isEqualTo("second");
        var queries =
                new SkillQueryRepository(
                        MybatisTestSupport.mapper(
                                PmgSkillMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillVersionMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillAssetMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillMcpRequirementMapper.class, jdbcTemplate.getDataSource()),
                        new JsonColumnMapper(new ObjectMapper()));
        assertThat(queries.findById(skillId).orElseThrow().versions()).hasSize(1);
        var bindings =
                new AgentCommandRepository(
                        MybatisTestSupport.mapper(
                                PmgSkillMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillVersionMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgMcpServerMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillMcpRequirementMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgAgentMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgAgentSkillBindingMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgAgentMcpBindingMapper.class, jdbcTemplate.getDataSource()),
                        new JsonColumnMapper(new ObjectMapper()),
                        new com.agentscope.platform.config.PlatformProperties());
        var deletedBindings =
                transactionTemplate.execute(status -> bindings.findSkillVersions(List.of(latest)));
        assertThat(deletedBindings).isEmpty();
        String third =
                transactionTemplate.execute(
                        status ->
                                repository.insertVersion(
                                        repository.lockSkill(skillId).orElseThrow(),
                                        new SkillVersionCreateRequest("third", "", true, null),
                                        List.of()));
        assertThat(versionValue(third, "version_no")).isEqualTo("3");
        transactionTemplate.executeWithoutResult(status -> deletions.deleteSkill(skillId));
        assertThat(queries.findById(skillId)).isEmpty();
        assertThat(queries.findAll()).isEmpty();
        assertThat(repository.lockSkill(skillId)).isEmpty();
        assertThat(versionValue(original, "markdown")).isEqualTo("initial-v1");
        jdbcTemplate.update(
                "UPDATE pmg_skill SET skill_type = 'orchestrator' WHERE id = ?", skillId);
        var mapper = new ObjectMapper();
        var runtime =
                new RuntimeConfigurationRepository(
                        MybatisTestSupport.mapper(
                                PmgAgentMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                JngAgentSessionMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgAgentSkillBindingMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillVersionMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgSkillAssetMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgAgentMcpBindingMapper.class, jdbcTemplate.getDataSource()),
                        MybatisTestSupport.mapper(
                                PmgMcpServerMapper.class, jdbcTemplate.getDataSource()),
                        new JsonColumnMapper(mapper),
                        org.mockito.Mockito.mock(
                                com.agentscope.platform.storage.SkillObjectStorage.class));
        var snapshot =
                mapper.valueToTree(
                        List.of(
                                java.util.Map.of(
                                        "type",
                                        "agent",
                                        "agent_id",
                                        "old-agent",
                                        "name",
                                        "原助手",
                                        "system_prompt",
                                        "原提示",
                                        "model_name",
                                        "model",
                                        "max_iterations",
                                        10),
                                java.util.Map.of(
                                        "type",
                                        "skill",
                                        "skill_id",
                                        skillId,
                                        "skill_version_id",
                                        original,
                                        "role",
                                        "orchestrator")));
        assertThat(runtime.findPinnedAgent("old-agent", snapshot).skills())
                .singleElement()
                .satisfies(item -> assertThat(item.markdown()).isEqualTo("initial-v1"));
    }

    @Test
    void shouldRejectBoundResourcesAndVersionsOutsideTheSkill() {
        String skillId =
                transactionTemplate.execute(
                        status -> repository.insertSkill(skillRequest(true), List.of()));
        String versionId = latestVersionId(skillId);
        jdbcTemplate.update("INSERT INTO pmg_agent(id, name) VALUES ('agent', '分析助手')");
        jdbcTemplate.update(
                """
                INSERT INTO pmg_agent_skill_binding(id, agent_id, skill_id, skill_version_id)
                VALUES ('binding', 'agent', ?, ?)
                """,
                skillId,
                versionId);
        var deletions = new com.agentscope.platform.service.SkillDeletionService(repository);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () ->
                                transactionTemplate.executeWithoutResult(
                                        status -> deletions.deleteSkill(skillId)))
                .isInstanceOf(com.agentscope.platform.common.exception.ApiRequestException.class)
                .hasMessageContaining("分析助手");
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () ->
                                transactionTemplate.executeWithoutResult(
                                        status -> deletions.deleteVersion(skillId, versionId)))
                .isInstanceOf(com.agentscope.platform.common.exception.ApiRequestException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () ->
                                transactionTemplate.executeWithoutResult(
                                        status ->
                                                deletions.deleteVersion(skillId, "other-version")))
                .isInstanceOf(
                        com.agentscope.platform.common.exception.ResourceNotFoundException.class);
        assertThat(versionValue(versionId, "status")).isEqualTo("published");
        jdbcTemplate.update("DELETE FROM pmg_agent_skill_binding");
        transactionTemplate.executeWithoutResult(
                status -> deletions.deleteVersion(skillId, versionId));
        assertThat(latestVersionId(skillId)).isNull();
        assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT status FROM pmg_skill WHERE id = ?", String.class, skillId))
                .isEqualTo("draft");
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () ->
                                transactionTemplate.executeWithoutResult(
                                        status -> deletions.deleteVersion(skillId, versionId)))
                .isInstanceOf(
                        com.agentscope.platform.common.exception.ResourceNotFoundException.class);
    }

    private String createConcurrentVersion(
            String skillId, String markdown, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        start.await();
        return transactionTemplate.execute(
                status -> {
                    SkillCommandRepository.SkillIdentity skill =
                            repository.lockSkill(skillId).orElseThrow();
                    return repository.insertVersion(
                            skill,
                            new SkillVersionCreateRequest(markdown, "concurrent", false, null),
                            List.of());
                });
    }

    private SkillCommandRepository repository(DataSource dataSource) {
        return new SkillCommandRepository(
                MybatisTestSupport.mapper(PmgSkillMapper.class, dataSource),
                MybatisTestSupport.mapper(PmgSkillVersionMapper.class, dataSource),
                MybatisTestSupport.mapper(PmgAgentSkillBindingMapper.class, dataSource),
                MybatisTestSupport.mapper(PmgMcpServerMapper.class, dataSource),
                MybatisTestSupport.mapper(PmgSkillAssetMapper.class, dataSource),
                MybatisTestSupport.mapper(PmgSkillMcpRequirementMapper.class, dataSource),
                new JsonColumnMapper(new ObjectMapper()));
    }

    private SkillCreateRequest skillRequest(boolean publish) {
        return new SkillCreateRequest(
                "test-skill",
                "Test skill",
                "description",
                "capability",
                "initial-v1",
                publish,
                List.of());
    }

    private String latestVersionId(String skillId) {
        return jdbcTemplate.queryForObject(
                "SELECT latest_version_id FROM pmg_skill WHERE id = ?", String.class, skillId);
    }

    private String versionValue(String versionId, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM pmg_skill_version WHERE id = ?",
                String.class,
                versionId);
    }

    private void createSchema() {
        jdbcTemplate.execute(
                "CREATE TABLE pmg_agent (id VARCHAR(36) PRIMARY KEY, name VARCHAR(128))");
        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_agent_skill_binding (id VARCHAR(36) PRIMARY KEY,
                    agent_id VARCHAR(36), skill_id VARCHAR(36), skill_version_id VARCHAR(36))
                """);

        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_skill (
                    id VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(128) NOT NULL UNIQUE,
                    display_name VARCHAR(160) NOT NULL,
                    description CLOB NOT NULL,
                    skill_type VARCHAR(24) NOT NULL,
                    status VARCHAR(20) NOT NULL,
                    latest_version_id VARCHAR(36),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
                )
                """);
        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_skill_version (
                    id VARCHAR(36) PRIMARY KEY,
                    skill_id VARCHAR(36) NOT NULL,
                    version_no INT NOT NULL,
                    markdown CLOB NOT NULL,
                    checksum VARCHAR(64) NOT NULL,
                    status VARCHAR(20) NOT NULL,
                    change_note VARCHAR(500) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    UNIQUE (skill_id, version_no)
                )
                """);
        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_skill_asset (
                    id VARCHAR(36) PRIMARY KEY,
                    skill_version_id VARCHAR(36) NOT NULL,
                    resource_type VARCHAR(20) NOT NULL,
                    relative_path VARCHAR(500) NOT NULL,
                    content CLOB NOT NULL,
                    object_key VARCHAR(500),
                    media_type VARCHAR(120) NOT NULL,
                    size_bytes INT NOT NULL,
                    checksum VARCHAR(64) NOT NULL
                )
                """);
        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_mcp_server (
                    id VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(128) NOT NULL,
                    display_name VARCHAR(160),
                    tool_allowlist_json CLOB NOT NULL
                )
                """);
        jdbcTemplate.execute(
                """
                CREATE TABLE pmg_skill_mcp_requirement (
                    id VARCHAR(36) PRIMARY KEY,
                    skill_id VARCHAR(36) NOT NULL,
                    mcp_server_id VARCHAR(36) NOT NULL,
                    required_tools_json CLOB NOT NULL,
                    required BOOLEAN NOT NULL
                )
                """);
    }
}
