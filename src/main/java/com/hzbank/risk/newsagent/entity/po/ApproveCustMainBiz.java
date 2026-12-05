package com.hzbank.risk.newsagent.entity.po;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * 客户主营业务报表（每日全量）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName(value = "APPROVE_CUST_MAIN_BIZ")
public class ApproveCustMainBiz {

    /**
     * 数据日期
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
     * 指标键
     */
    @TableField(value = "INDEX_KEY")
    private String indexKey;

    /**
     * 指标值
     */
    @TableField(value = "INDEX_VALUES")
    private String indexValues;

    /**
     * 汇聚平台抽数日期
     */
    @TableField(value = "ROW_DATE")
    private Date rowDate;
}
