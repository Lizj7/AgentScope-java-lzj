package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * ods抽数配置
 *
 * @author kf0511
 * @date 2023/4/3 20:04
 */
@Data
@TableName("pmg_ods_hand_out")
@Schema(description = "ods 抽数配置表")
public class PmgOdsHandOut implements Serializable {

    private static final long serialVersionUID = 5592682050566262199L;

    /**
     * 自增ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField(value = "busi_date")
    private String busiDate;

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

}
