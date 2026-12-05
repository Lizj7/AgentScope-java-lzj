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
 * 舆情文件详情表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName(value = "bsg_news_file_detail")
public class BsgNewsFileDetail {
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
     * 批次号（26 位）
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
     * 文件名称
     */
    @TableField(value = "file_name")
    private String fileName;

    /**
     * 优先级（数字越大优先级越高）
     */
    @TableField(value = "priority")
    private Integer priority;

    /**
     * 文件编号（ECM 返回）
     */
    @TableField(value = "file_no")
    private String fileNo;

    /**
     * 文件格式（docx/pdf/doc 等）
     */
    @TableField(value = "format")
    private String format;

    /**
     * 文件大小（字节）
     */
    @TableField(value = "file_size")
    private Long fileSize;

    /**
     * 数据来源 (file, structure_data)
     */
    @TableField(value = "data_source")
    private String dataSource;

    /**
     * 关联关系（JSON 格式，仅结构化数据）
     */
    @TableField(value = "relation_info")
    private String relationInfo;

    /**
     * 状态（0：未处理，1：已处理，2：处理中，3：异常跳过）
     */
    @TableField(value = "status")
    private Integer status;

    /**
     * 错误信息
     */
    @TableField(value = "err_msg")
    private String errMsg;

    /**
     * 创建时间
     */
    @TableField(value = "create_time")
    private Date createTime;

    /**
     * 修改时间
     */
    @TableField(value = "update_time")
    private Date updateTime;
}
