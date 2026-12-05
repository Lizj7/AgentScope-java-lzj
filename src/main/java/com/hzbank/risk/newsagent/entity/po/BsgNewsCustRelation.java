package com.hzbank.risk.newsagent.entity.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * 客户关系（一对多信息）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName(value = "bsg_news_cust_relation")
public class BsgNewsCustRelation {
    /**
     * 自增 ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 协议号
     */
    @TableField(value = "agreement_no")
    private String agreementNo;

    /**
     * 关联批次编号
     */
    @TableField(value = "bat_no")
    private String batNo;

    /**
     * 客户名称
     */
    @TableField(value = "cust_name")
    private String custName;

    /**
     * 客户编号
     */
    @TableField(value = "cust_no")
    private String custNo;

    /**
     * 客户类型（1：个人，2：企业）
     */
    @TableField(value = "cust_type")
    private Integer custType;

    /**
     * 关联公司名称
     */
    @TableField(value = "related_company_name")
    private String relatedCompanyName;

    /**
     * 上下游类型（0：上游供应商，1：下游客户）
     */
    @TableField(value = "relation_type")
    private Integer relationType;

    /**
     * 占比类型（0：供应占比，1：销售占比）
     */
    @TableField(value = "ratio_type")
    private Integer ratioType;

    /**
     * 占比值（百分比，如 25.50 表示 25.5%）
     */
    @TableField(value = "ratio_value")
    private Double ratioValue;

    /**
     * 结果来源 (file, structure_data)
     */
    @TableField(value = "result_source")
    private String resultSource;

    /**
     * 关联公司客户号
     */
    @TableField(value = "related_company_cust_no")
    private String relatedCompanyCustNo;

    /**
     * 处理状态（PENDING：待处理，SUCCESS：处理成功，FAIL：处理失败）
     */
    @TableField(value = "process_status")
    private String processStatus;

    /**
     * 报错原因
     */
    @TableField(value = "process_error_msg")
    private String processErrorMsg;

    /**
     * 创建时间
     */
    @TableField(value = "create_time")
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time")
    private Date updateTime;
}
