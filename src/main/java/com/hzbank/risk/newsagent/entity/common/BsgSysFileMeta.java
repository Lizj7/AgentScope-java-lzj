package com.hzbank.risk.newsagent.entity.common;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 文件上传记录表
 *
 * @author yf014
 */
@Data
@TableName("bsg_sys_file_meta")
public class BsgSysFileMeta {

    /**
     * 文件编号
     */
    @TableId(value = "file_serial_no", type = IdType.AUTO)
    private Long fileSerialNo;

    /**
     * 文件名
     */
    @TableField(value = "file_name")
    private String fileName;

    /**
     * 原文件名
     */
    @TableField(value = "original_file_name")
    private String originalFileName;

    /**
     * 文件类型
     */
    @TableField(value = "file_type")
    private String fileType;

    /**
     * 文件大小
     */
    @TableField(value = "file_size")
    private Long fileSize;

    /**
     * 存储文件路径
     */
    @TableField(value = "file_path")
    private String filePath;

    /**
     * 文件状态
     */
    @TableField(value = "file_status")
    private Integer fileStatus;

    /**
     * 批次号
     */
    @TableField(value = "bat_no")
    private String batNo;

    /**
     * 模型内容码
     */
    @TableField(value = "content_id")
    private String contentId;

    /**
     * 上传操作员
     */
    @TableField(value = "upload_oper")
    private String uploadOper;

    /**
     * 上传日期
     */
    @TableField(value = "upload_date")
    private Date uploadDate;

    /**
     * 删除操作员
     */
    @TableField(value = "delete_oper")
    private String deleteOper;

    /**
     * 删除日期
     */
    @TableField(value = "delete_date")
    private Date deleteDate;

}