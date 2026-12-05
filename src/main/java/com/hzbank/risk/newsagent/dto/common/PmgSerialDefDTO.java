package com.hzbank.risk.newsagent.dto.common;

import lombok.Data;

/**
 * @author yf014
 */
@Data
public class PmgSerialDefDTO {

    /**
     * 序列编号
     */
    private Long serialNo;

    /**
     * 序列名称
     */
    private String serialName;

    /**
     * 序列对应的sequence
     */
    private String sequence;

    /**
     * 序列使用的模板编号
     */
    private Long templateCode;

}
