package com.hzbank.risk.newsagent.dto.common;

import lombok.Data;

/**
 * @author yf014
 */
@Data
public class PmgTemplateFactDTO {

    /**
     * 要素编号
     */
    private Long templateFactCode;

    /**
     * 模板编号
     */
    private Long templateCode;

    /**
     * 要素类型
     */
    private Integer factType;

    /**
     * 模式/值/长度
     */
    private String factValue;

    /**
     * 要素排序
     */
    private Integer factOrder;

}
