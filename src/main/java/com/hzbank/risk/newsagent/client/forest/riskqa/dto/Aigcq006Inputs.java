package com.hzbank.risk.newsagent.client.forest.riskqa.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

import java.util.List;

/**
 * AIGCQ006 风险问答请求中的 inputs 节点。
 * <p>
 * token / operNo 由调用方从 {@code OperBaseInfo}（当前登录上下文）取值后传入，
 * qa_mode / appNo / loginChannel 来自配置，CDIds 固定空数组。
 *
 * @author cbow
 */
@Data
public class Aigcq006Inputs {

    /**
     * 问答模式，如"智能模式"
     */
    @JSONField(name = "qa_mode")
    private String qaMode;

    /**
     * 登录 token（JWT），取自 OperBaseInfo
     */
    private String token;

    /**
     * 应用编号
     */
    private String appNo;

    /**
     * 操作员编号，取自 OperBaseInfo
     */
    private String operNo;

    /**
     * 登录渠道
     */
    private String loginChannel;

    /**
     * CD 标识列表，固定空数组
     */
    @JSONField(name = "CDIds")
    private List<String> cdIds;
}
