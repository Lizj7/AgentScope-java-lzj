package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * ods抽数记录表
 *
 * @author kf0511
 * @date 2023/4/4 16:32
 */
@Data
@TableName("jng_ods_hand_log")
public class JngOdsHandLog {

    /**
     * 自增ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField(value = "reg_date")
    private Date regDate;

    @TableField(value = "busi_date")
    private Date busiDate;

    /**
     * 分发Id
     */
    @TableField("dispatcher_id")
    private String dispatcherId;

    /**
     * 目标库用户
     */
    @TableField("target_owner")
    private String targetOwner;

    /**
     * 目标库表名
     */
    @TableField("ttable_name")
    private String ttableName;

    /**
     * 汇聚平台用户名
     */
    @TableField("source_owner")
    private String sourceOwner;

    /**
     * 汇聚平台表名
     */
    @TableField("stable_name")
    private String stableName;

    /**
     * 请求条件标识(可选row_date或者data_dt)
     */
    @TableField("flag")
    private String flag;

    /**
     * 数仓标识
     */
    @TableField("dw_flag")
    private String dwFlag;

    /**
     * 全删或增量删
     */
    @TableField("del_flag")
    private String delFlag;

    /**
     * 插入条件
     */
    @TableField("insert_condition")
    private String insertCondition;

    /**
     * 删除条件
     */
    @TableField("delete_condition")
    private String deleteCondition;

    /**
     * 成功标识1是0否
     */
    @TableField("reg_code")
    private String regCode;

    /**
     * 错误信息
     */
    @TableField("reg_msg")
    private String regMsg;

}
