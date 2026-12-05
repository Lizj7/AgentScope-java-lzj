package com.hzbank.risk.newsagent.dto.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @author yf014
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueryFilterDTO {

    /**
     * 字段编号
     */
    private String itemNo;

    /**
     * 判断条件
     */
    private String dealType;

    /**
     * 判断值1
     */
    private Object data1;

    /**
     * 判断值2
     */
    private Object data2;

    /**
     * should
     */
    private List<QueryFilterDTO> orList;

    /**
     * must
     */
    private List<QueryFilterDTO> andList;

    /**
     * boost
     */
    private Float boost;

}
