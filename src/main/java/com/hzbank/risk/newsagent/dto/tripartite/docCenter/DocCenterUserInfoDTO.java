package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import com.alibaba.fastjson.annotation.JSONField;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author kf1265
 * @data 2025/9/15 16:10
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DocCenterUserInfoDTO {

    @JSONField(name = "id")
    private String id;

    @JSONField(name = "name")
    private String name;

    @JSONField(name = "permission")
    private String permission;

}
