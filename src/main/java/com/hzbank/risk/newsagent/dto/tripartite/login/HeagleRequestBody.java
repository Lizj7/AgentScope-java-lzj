package com.hzbank.risk.newsagent.dto.tripartite.login;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author kf5786
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HeagleRequestBody {

    /**
     * 应用编号
     */
    private String appno;

    /**
     * token
     */
    private String token;

    /**
     * 操作员号
     */
    private String operNo;

    /**
     * 登录渠道，默认PC
     */
    @Builder.Default
    private String channel = "PC";

}