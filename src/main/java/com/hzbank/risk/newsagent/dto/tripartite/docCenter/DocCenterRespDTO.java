package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import com.alibaba.fastjson.annotation.JSONField;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author kf1265
 * @data 2025/9/15 16:14
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DocCenterRespDTO {

    @JSONField(name = "file")
    private DocCenterFileInfoDTO file;

    @JSONField(name = "user")
    private DocCenterUserInfoDTO user;

}
