package com.hzbank.risk.newsagent.dto.platform;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 技能构建会话可变 DTO，用于局部更新场景。
 *
 * @author yf014
 */
@Data
public class SkillBuilderSessionDTO {

    private String id;
    private String title;
    private String status;
    private String suggestedName;
    private String suggestedDisplayName;
    private String suggestedDescription;
    private String suggestedSkillType;
    private String draftMarkdown;
    private int readiness;
    private List<String> missingInformation;
    private JsonNode resourceStructure;
    private String publishedSkillId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SkillBuilderViews.SkillBuilderMessageView> messages;
    private List<SkillBuilderViews.SkillBuilderAssetView> assets;
    private Map<String, Object> loop;

}
