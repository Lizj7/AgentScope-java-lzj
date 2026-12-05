package com.hzbank.risk.newsagent.entity.po;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * 生效协议尽调报告附件表 (首次全量，后续每日增量)
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName(value = "APPROVE_EFFECT_DUE_FILE")
public class ApproveEffectDueFile {

    /**
     * 数据日期（协议生效日期）
     */
    @TableField(value = "DATA_DT")
    private Date dataDt;

    /**
     * 客户号
     */
    @TableField(value = "OBJ_NO")
    private String objNo;

    /**
     * 协议号
     */
    @TableField(value = "AGREEMENT_NO")
    private String agreementNo;

    /**
     * 协议类型
     */
    @TableField(value = "AGREEMENT_MODE")
    private String agreementMode;

    /**
     * 尽调报告附件编号
     */
    @TableField(value = "BAT_NO")
    private String batNo;

    /**
     * 汇聚平台抽数日期
     */
    @TableField(value = "ROW_DATE")
    private Date rowDate;
}
