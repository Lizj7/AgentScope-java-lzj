package com.hzbank.risk.newsagent.dto.common;

import lombok.Data;

/**
 * @author yf014
 */
@Data
public class ConditionDTO {

    /**
     * 判断类型
     */
    private String type;

    /**
     * 字段
     */
    private String column;

    /**
     * 字段值
     */
    private Object value;

    public ConditionDTO(String type, String column, Object value) {
        this.type = type;
        this.column = column;
        this.value = value;
    }

}
