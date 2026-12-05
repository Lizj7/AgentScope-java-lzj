package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 模板要素定义表
 *
 * @author yf014
 */
@Data
@TableName("pmg_template_fact")
public class PmgTemplateFact {

    /**
     * 要素编号
     */
    @TableId(value = "template_fact_code", type = IdType.AUTO)
    private Long templateFactCode;

    /**
     * 模板编号
     */
    @TableField(value = "template_code")
    private Long templateCode;

    /**
     * 要素类型
     */
    @TableField(value = "fact_type")
    private Integer factType;

    /**
     * 模式/值/长度
     */
    @TableField(value = "fact_value")
    private String factValue;

    /**
     * 要素排序
     */
    @TableField(value = "fact_order")
    private Integer factOrder;

}
