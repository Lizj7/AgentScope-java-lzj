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
public class HeagleResponseBody {

    /**
     * sessionId
     */
    private String sessionId;

    /**
     * 机构号
     */
    private String nodeCode;

    /**
     * 机构名称
     */
    private String nodeName;

    /**
     * 业务时间
     */
    private String businessDate;

}