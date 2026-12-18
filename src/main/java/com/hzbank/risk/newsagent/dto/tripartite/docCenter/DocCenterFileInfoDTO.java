package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import com.alibaba.fastjson.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author kf1265
 * @data 2025/9/15 16:06
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DocCenterFileInfoDTO {

    @JSONField(name = "id")
    private String id;

    @JSONField(name = "name")
    private String name;

    @JSONField(name = "version")
    private Integer version;

    @JSONField(name = "readonly")
    private Boolean readonly;

    @JSONField(name = "size")
    private Long size;

    @JSONField(name = "creator")
    private String creator;

    @JSONField(name = "create_time")
    private Long createTime;

    @JSONField(name = "modifier")
    private String modifier;

    @JSONField(name = "modify_time")
    private Long modifyTime;

    @JSONField(name = "download_url")
    private String downloadUrl;

    @JSONField(name = "preview_pages")
    private Integer previewPages;

    @JSONField(name = "user_acl")
    private DocCenterUserAclDTO userAcl;

}
