package com.hzbank.risk.newsagent.dto.tripartite.newspatrol;

import com.alibaba.excel.annotation.ExcelProperty;
import com.hzbank.risk.newsagent.config.excel.LocalDateConverter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 舆情排查客户名单 Excel 导出 VO。
 * <p>
 * 与 {@code BsgNewsPatrolCustomersEntity} 字段一一对应（仅导出列），
 * 独立于 Entity 以避免 EasyExcel 注解污染其他序列化链路。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NewsPatrolCustomerExportVO {

    @ExcelProperty("客户编号")
    private String customerCode;

    @ExcelProperty("客户名称")
    private String customerName;

    @ExcelProperty("客户类型")
    private String customerType;

    @ExcelProperty(value = "预警日期", converter = LocalDateConverter.class)
    private LocalDate warningDate;

    @ExcelProperty("行业集合")
    private String industryAgg;

    @ExcelProperty("所属机构")
    private String nodeName;

    @ExcelProperty("所属团队")
    private String teamName;

    @ExcelProperty("业务品种")
    private String busiType;

    /** 用信余额（固定两位小数展示字符串，如 "1.50"），由 pageCustomers 填充。 */
    @ExcelProperty("用信余额")
    private String usedAmtStr;

    @ExcelProperty("所属条线")
    private String bizLine;

    @ExcelProperty("担保方式")
    private String guarMode;

    @ExcelProperty("传导类型")
    private String conductionType;
}
