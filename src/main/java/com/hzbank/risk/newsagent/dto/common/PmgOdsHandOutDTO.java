package com.hzbank.risk.newsagent.dto.common;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import lombok.Data;

/**
 * @author kf0511
 * @date 2023/4/3 20:23
 */
@Data
public class PmgOdsHandOutDTO {

    private Long id;

    /**
     * 抽数日期
     */
    @JsonFormat(pattern = DateTimeConstant.DATE_TIME_PATTERN, timezone = DateTimeConstant.TIME_ZONE)
    private String busiDate;

    /**
     * 分发id
     */
    private String dispatcherId;

    /**
     * 目标库用户
     */
    private String targetOwner;

    /**
     *
     */
    private String ttableName;

    /**
     * 汇聚平台用户名
     */
    private String sourceOwner;

    /**
     *
     */
    private String stableName;

    /**
     *
     */
    private String flag;

    /**
     *
     */
    private String dwFlag;

    /**
     *
     */
    private String delFlag;

    /**
     *
     */
    private String insertCondition;

    /**
     *
     */
    private String deleteCondition;

}
