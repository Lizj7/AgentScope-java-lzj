package com.hzbank.risk.newsagent.service.skillbuilder;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/** SkillBuilderModels 类型，封装当前模块的数据与行为。 */
public final class SkillBuilderModels {

    /** 创建业务对象并返回处理结果。 */
    private SkillBuilderModels() {}

    /** BuilderContext 类型，封装当前模块的数据与行为。 */
    public record BuilderContext(
            String sessionId,
            String status,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            String draftMarkdown,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure,
            List<BuilderMessage> messages,
            List<BuilderAsset> assets) {}

    /** BuilderMessage 类型，封装当前模块的数据与行为。 */
    public record BuilderMessage(String role, String content) {}

    /** BuilderAsset 类型，封装当前模块的数据与行为。 */
    public record BuilderAsset(
            String resourceType, String relativePath, String content, int sizeBytes) {}

    /** BuilderTurn 类型，封装当前模块的数据与行为。 */
    public record BuilderTurn(
            String assistantMessage,
            String draftMarkdown,
            String suggestedName,
            String suggestedDisplayName,
            String suggestedDescription,
            String suggestedSkillType,
            int readiness,
            List<String> missingInformation,
            JsonNode resourceStructure) {}
}
