package com.agentscope.platform.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderAssetRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderCreateRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderMessageRequest;
import com.agentscope.platform.api.dto.SkillBuilderRequests.SkillBuilderPublishRequest;
import com.agentscope.platform.api.dto.SkillBuilderViews.SkillBuilderSessionView;
import com.agentscope.platform.api.dto.SkillViews.SkillView;
import com.agentscope.platform.persistence.JsonColumnMapper;
import com.agentscope.platform.persistence.SkillBuilderCommandRepository;
import com.agentscope.platform.persistence.SkillBuilderQueryRepository;
import com.agentscope.platform.persistence.SkillCommandRepository;
import com.agentscope.platform.persistence.SkillQueryRepository;
import com.agentscope.platform.skillbuilder.SkillBuilderGenerator;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;
import com.agentscope.platform.workflow.WorkflowManifestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import com.agentscope.platform.storage.SkillObjectStorage;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class SkillBuilderCommandServiceTest {

    private JdbcTemplate jdbcTemplate;

    private SkillBuilderCommandService service;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:skill-builder;MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbcTemplate = new JdbcTemplate(dataSource);
        createSchema();
        service = service(dataSource);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.execute("DROP ALL OBJECTS");
    }

    @Test
    void shouldCompleteConversationManageAssetsPublishAndBecomeReadOnly() {
        SkillBuilderSessionView session = service.createSession(
                new SkillBuilderCreateRequest("Create a review skill"));
        assertThat(session.messages()).extracting(message -> message.role())
                .containsExactly("user", "assistant");

        session = service.sendMessage(
                session.id(),
                new SkillBuilderMessageRequest("Use a rules reference"));
        assertThat(session.messages()).hasSize(4);
        String sessionId = session.id();

        assertThat(service.addAsset(
                sessionId,
                new SkillBuilderAssetRequest(
                        "reference",
                        "references/rules.md",
                        "review rules",
                        "text/markdown")).sizeBytes()).isEqualTo(12);

        SkillView skill = service.publish(
                sessionId,
                new SkillBuilderPublishRequest(
                        "review-skill",
                        "Review skill",
                        "Review content against rules",
                        "capability",
                        "# Review content",
                        List.of()));
        assertThat(skill.status()).isEqualTo("published");
        String key = jdbcTemplate.queryForObject(
                "SELECT object_key FROM jng_skill_builder_asset WHERE session_id = ?", String.class, sessionId);
        assertThat(key).startsWith("attachments/sha256/");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT content FROM jng_skill_builder_asset WHERE session_id = ?", String.class, sessionId))
                .isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT object_key FROM pmg_skill_asset WHERE skill_version_id = ?",
                String.class, skill.latestVersionId())).isEqualTo(key);
        assertThat(skill.versions()).singleElement()
                .satisfies(version -> assertThat(version.assets()).hasSize(1));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM jng_skill_builder_session WHERE id = ?",
                String.class,
                sessionId)).isEqualTo("published");

        assertThatThrownBy(() -> service.sendMessage(
                sessionId,
                new SkillBuilderMessageRequest("change it")))
                .isInstanceOfSatisfying(ApiRequestException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void shouldEnforceResourcePathByteLimitAndMissingDeleteContract() {
        String sessionId = service.createSession(
                new SkillBuilderCreateRequest("Create a resource skill")).id();

        assertThatThrownBy(() -> service.addAsset(
                sessionId,
                new SkillBuilderAssetRequest(
                        "reference",
                        "references/../secret.md",
                        "secret",
                        "text/markdown")))
                .isInstanceOfSatisfying(ApiRequestException.class, exception ->
                        assertThat(exception.getStatus())
                                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        assertThatThrownBy(() -> service.addAsset(
                sessionId,
                new SkillBuilderAssetRequest(
                        "reference",
                        "references/large.md",
                        "界".repeat(400_000),
                        "text/markdown")))
                .isInstanceOfSatisfying(ApiRequestException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE));
        assertThatThrownBy(() -> service.deleteAsset(sessionId, "missing"))
                .isInstanceOf(com.agentscope.platform.api.ResourceNotFoundException.class);
    }

    @Test
    void shouldImportBinaryPackageAndPublishWithoutCallingTheModel() {
        byte[] binary = {0, (byte) 255, 1, (byte) 128};
        String markdown = "---\nname: zip-skill\ndescription: ZIP skill\n---\n# Use the package\n";
        byte[] zip = com.agentscope.platform.skillbuilder.SkillArchiveCodec.write(markdown, List.of(
                new com.agentscope.platform.skillbuilder.SkillArchiveCodec.Resource(
                        "templates/example.docx", binary, "application/octet-stream")));
        var builder = service.importPackage(zip);
        assertThat(builder.draftMarkdown()).isEqualTo(markdown);
        assertThat(builder.assets()).singleElement().satisfies(asset -> {
            assertThat(asset.relativePath()).isEqualTo("templates/example.docx");
            assertThat(asset.sizeBytes()).isEqualTo(binary.length);
        });
        var skill = service.publish(builder.id(), new SkillBuilderPublishRequest(
                "zip-skill", "Zip skill", "ZIP skill", "capability", markdown, List.of()));
        assertThat(skill.versions()).singleElement().satisfies(version -> assertThat(version.assets()).hasSize(1));
        var second = service.importPackage(zip);
        var updated = service.publishAsVersion(second.id(), skill.id(), new SkillBuilderPublishRequest(
                "zip-skill", "Zip skill", "ZIP skill", "capability", markdown, List.of()));
        assertThat(updated.versions()).hasSize(2);
    }

    private SkillObjectStorage storage() {
        SkillObjectStorage storage = mock(SkillObjectStorage.class);
        java.util.Map<String, byte[]> contents = new java.util.HashMap<>();
        when(storage.storeBytes(org.mockito.ArgumentMatchers.any(byte[].class), anyString())).thenAnswer(call -> {
            byte[] content = call.getArgument(0);
            String checksum = com.agentscope.platform.skillbuilder.SkillMarkdownSupport.sha256(content);
            String key = "attachments/sha256/" + checksum;
            contents.put(key, content);
            return key;
        });
        when(storage.readBytes(anyString(), anyString(), anyString()))
                .thenAnswer(call -> contents.get((String) call.getArgument(1)));
        return storage;
    }

    private SkillBuilderCommandService service(DataSource dataSource) {
        ObjectMapper objectMapper = new ObjectMapper();
        JsonColumnMapper jsonMapper = new JsonColumnMapper(objectMapper);
        NamedParameterJdbcTemplate named = new NamedParameterJdbcTemplate(dataSource);
        SkillBuilderCommandRepository commandRepository =
                new SkillBuilderCommandRepository(named, jsonMapper, storage());
        SkillBuilderQueryRepository queryRepository =
                new SkillBuilderQueryRepository(named, jsonMapper);
        SkillCommandRepository skillCommandRepository =
                new SkillCommandRepository(named, jsonMapper);
        SkillQueryRepository skillQueryRepository =
                new SkillQueryRepository(named, jsonMapper);
        SkillBuilderGenerator generator = context -> new BuilderTurn(
                "Draft updated",
                "---\nname: review-skill\ndescription: review\n---\n\n# Review\n",
                "review-skill",
                "Review skill",
                "Review content against rules",
                "capability",
                90,
                List.of(),
                objectMapper.createArrayNode());
        return new SkillBuilderCommandService(
                commandRepository,
                queryRepository,
                skillCommandRepository,
                skillQueryRepository,
                generator,
                new WorkflowManifestValidator(),
                objectMapper);
    }

    private void createSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE jng_skill_builder_session (
                    id VARCHAR(36) PRIMARY KEY,
                    title VARCHAR(300) NOT NULL,
                    status VARCHAR(24) NOT NULL,
                    suggested_name VARCHAR(128) NOT NULL,
                    suggested_display_name VARCHAR(160) NOT NULL,
                    suggested_description CLOB NOT NULL,
                    suggested_skill_type VARCHAR(24) NOT NULL,
                    draft_markdown CLOB NOT NULL,
                    readiness INT NOT NULL,
                    missing_information_json VARCHAR(10000) NOT NULL,
                    resource_structure_json VARCHAR(10000) NOT NULL,
                    published_skill_id VARCHAR(36),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE jng_skill_builder_message (
                    id VARCHAR(36) PRIMARY KEY,
                    session_id VARCHAR(36) NOT NULL,
                    sequence_no INT NOT NULL,
                    role VARCHAR(20) NOT NULL,
                    content CLOB NOT NULL,
                    object_key VARCHAR(500),
                    metadata_json VARCHAR(10000) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    UNIQUE (session_id, sequence_no)
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE jng_skill_builder_asset (
                    id VARCHAR(36) PRIMARY KEY,
                    session_id VARCHAR(36) NOT NULL,
                    resource_type VARCHAR(20) NOT NULL,
                    relative_path VARCHAR(500) NOT NULL,
                    content CLOB NOT NULL,
                    object_key VARCHAR(500),
                    media_type VARCHAR(120) NOT NULL,
                    size_bytes INT NOT NULL,
                    checksum VARCHAR(64) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    UNIQUE (session_id, relative_path)
                )
                """);
        jdbcTemplate.execute("""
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
        jdbcTemplate.execute("""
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
        jdbcTemplate.execute("""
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
        jdbcTemplate.execute("""
                CREATE TABLE pmg_mcp_server (
                    id VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(128) NOT NULL,
                    display_name VARCHAR(160) NOT NULL,
                    tool_allowlist_json VARCHAR(10000) NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE pmg_skill_mcp_requirement (
                    id VARCHAR(36) PRIMARY KEY,
                    skill_id VARCHAR(36) NOT NULL,
                    mcp_server_id VARCHAR(36) NOT NULL,
                    required_tools_json VARCHAR(10000) NOT NULL,
                    required BOOLEAN NOT NULL
                )
                """);
    }
}
