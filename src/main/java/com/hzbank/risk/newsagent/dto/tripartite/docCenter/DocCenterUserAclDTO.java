package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import com.alibaba.fastjson.annotation.JSONField;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author kf1265
 * @data 2025/9/15 16:01
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DocCenterUserAclDTO {

    @JSONField(name = "rename")
    private Integer rename;

    @JSONField(name = "history")
    private Integer history;

    @JSONField(name = "copy")
    private Integer copy;

    @JSONField(name = "export")
    private Integer export;

    @JSONField(name = "print")
    private Integer print;


}
