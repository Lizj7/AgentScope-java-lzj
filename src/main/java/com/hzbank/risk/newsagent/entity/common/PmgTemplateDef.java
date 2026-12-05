package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 模板定义表
 *
 * @author yf014
 */
@Data
@TableName("pmg_template_def")
public class PmgTemplateDef {

    /**
     * 模板编号
     */
    @TableId(value = "template_code", type = IdType.AUTO)
    private Long templateCode;

    /**
     * 模版描述
     */
    @TableField(value = "template_desc")
    private String templateDesc;

}
