package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 序列定义表
 *
 * @author yf014
 */
@Data
@TableName("pmg_serial_def")
public class PmgSerialDef {

    /**
     * 序列编号
     */
    @TableId(value = "serial_no", type = IdType.AUTO)
    private Long serialNo;

    /**
     * 序列名称
     */
    @TableField(value = "serial_name")
    private String serialName;

    /**
     * 序列对应的sequence
     */
    @TableField(value = "sequence")
    private String sequence;

    /**
     * 序列使用的模板编号
     */
    @TableField(value = "template_code")
    private Long templateCode;

}
