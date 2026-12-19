package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 舆情排查名单 Excel 生成服务：严格对齐 {@link PatrolReportPdfService} 中「三、排查名单」的
 * 9 列表头、列顺序与字段展示规则，输出带样式、冻结首行与纯字符宽度的 `.xlsx` 字节流。
 */
@Slf4j
@Service
public class PatrolListExcelService {

    /** 排查名单工作表名称。 */
    public static final String SHEET_NAME = "排查名单";

    /** 排查名单表头列名（严格对齐分析报告 PDF「三、排查名单」）。 */
    public static final List<String> HEADERS =
            List.of("序号", "客户名称", "客户号", "传导类型", "条线", "所属机构", "业务品种", "用信余额", "担保方式");

    /** 字体名称。 */
    private static final String FONT_NAME = "微软雅黑";

    /** 各列最小字符宽度（与 {@link #HEADERS} 下标一一对应）。 */
    private static final int[] MIN_COL_WIDTHS = {8, 22, 16, 12, 12, 18, 16, 14, 12};

    /** 各列最大字符宽度（与 {@link #HEADERS} 下标一一对应）。 */
    private static final int[] MAX_COL_WIDTHS = {12, 48, 28, 16, 20, 40, 28, 22, 24};

    /**
     * 将排查客户明细列表渲染为 `.xlsx` 二进制字节数组。
     *
     * @param customers 排查客户明细列表（可空；空名单仍输出含 9 列表头、0 条数据行的合法 Excel）
     * @return `.xlsx` 文件字节数组
     */
    public byte[] renderPatrolListExcel(List<BsgNewsPatrolCustomersEntity> customers) {
        List<BsgNewsPatrolCustomersEntity> safeCustomers = customers == null ? List.of() : customers;
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(SHEET_NAME);
            sheet.createFreezePane(0, 1);

            DataFormat dataFormat = workbook.createDataFormat();
            CellStyle[] headerStyles = createHeaderStyles(workbook);
            RowStyles rowStyles = createRowStyles(workbook, dataFormat);

            int[] maxCharWidths = new int[HEADERS.size()];
            writeHeaderRow(sheet, headerStyles, maxCharWidths);

            for (int i = 0; i < safeCustomers.size(); i++) {
                BsgNewsPatrolCustomersEntity customer = safeCustomers.get(i);
                writeDataRow(sheet, i + 1, customer, rowStyles, maxCharWidths);
            }

            applyColumnWidths(sheet, maxCharWidths);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成排查名单 Excel 失败: " + e.getMessage(), e);
        }
    }

    /** 写入表头行并记录表头字符宽度。 */
    private void writeHeaderRow(Sheet sheet, CellStyle[] headerStyles, int[] maxCharWidths) {
        Row headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(24f);
        for (int col = 0; col < HEADERS.size(); col++) {
            String title = HEADERS.get(col);
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(title);
            cell.setCellStyle(headerStyles[col]);
            maxCharWidths[col] = Math.max(maxCharWidths[col], estimateDisplayWidth(title));
        }
    }

    /** 写入单条排查客户明细行并更新列宽统计。 */
    private void writeDataRow(
            Sheet sheet,
            int rowIndex,
            BsgNewsPatrolCustomersEntity customer,
            RowStyles styles,
            int[] maxCharWidths) {
        Row row = sheet.createRow(rowIndex);
        row.setHeightInPoints(20f);
        BsgNewsPatrolCustomersEntity safe = customer == null ? new BsgNewsPatrolCustomersEntity() : customer;

        // 0: 序号
        Cell seqCell = row.createCell(0);
        seqCell.setCellValue(rowIndex);
        seqCell.setCellStyle(styles.seqStyle());
        recordWidth(maxCharWidths, 0, String.valueOf(rowIndex));

        // 1: 客户名称
        writeTextCell(row, 1, orDash(safe.getCustomerName()), styles.wrapLeftStyle(), maxCharWidths);

        // 2: 客户号（强制文本格式 @，保留前导零且避免科学计数法）
        writeTextCell(row, 2, orDash(safe.getCustomerCode()), styles.codeTextStyle(), maxCharWidths);

        // 3: 传导类型
        writeTextCell(row, 3, orDash(safe.getConductionType()), styles.centerStyle(), maxCharWidths);

        // 4: 条线
        writeTextCell(row, 4, orDash(safe.getBizLine()), styles.leftStyle(), maxCharWidths);

        // 5: 所属机构（仅 nodeName，不拼接 teamName）
        writeTextCell(row, 5, orDash(safe.getNodeName()), styles.wrapLeftStyle(), maxCharWidths);

        // 6: 业务品种
        writeTextCell(row, 6, orDash(safe.getBusiType()), styles.leftStyle(), maxCharWidths);

        // 7: 用信余额
        writeUsedAmtCell(row, 7, safe, styles, maxCharWidths);

        // 8: 担保方式
        writeTextCell(row, 8, orDash(safe.getGuarMode()), styles.leftStyle(), maxCharWidths);
    }

    /** 写入文本单元格并更新字符宽度。 */
    private void writeTextCell(Row row, int col, String value, CellStyle style, int[] maxCharWidths) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
        recordWidth(maxCharWidths, col, value);
    }

    /**
     * 写入用信余额单元格：优先取 {@code usedAmt}（两位小数数值）；
     * 若为空则尝试解析 {@code usedAmtStr} 为 {@link BigDecimal}；解析失败保留原文，均为空写 {@code "-"}。
     */
    private void writeUsedAmtCell(
            Row row,
            int col,
            BsgNewsPatrolCustomersEntity customer,
            RowStyles styles,
            int[] maxCharWidths) {
        Cell cell = row.createCell(col);
        if (customer.getUsedAmt() != null) {
            BigDecimal scaled = customer.getUsedAmt().setScale(2, RoundingMode.HALF_UP);
            cell.setCellValue(scaled.doubleValue());
            cell.setCellStyle(styles.amountStyle());
            recordWidth(maxCharWidths, col, scaled.toPlainString());
            return;
        }
        String rawStr = customer.getUsedAmtStr();
        if (rawStr == null || rawStr.isBlank()) {
            cell.setCellValue("-");
            cell.setCellStyle(styles.rightTextStyle());
            recordWidth(maxCharWidths, col, "-");
            return;
        }
        String trimmed = rawStr.trim();
        try {
            BigDecimal scaled = new BigDecimal(trimmed.replace(",", "")).setScale(2, RoundingMode.HALF_UP);
            cell.setCellValue(scaled.doubleValue());
            cell.setCellStyle(styles.amountStyle());
            recordWidth(maxCharWidths, col, scaled.toPlainString());
        } catch (NumberFormatException ignored) {
            cell.setCellValue(trimmed);
            cell.setCellStyle(styles.rightTextStyle());
            recordWidth(maxCharWidths, col, trimmed);
        }
    }

    /** 构建表头样式数组（按列对齐方式与 PDF 保持一致）。 */
    private CellStyle[] createHeaderStyles(XSSFWorkbook workbook) {
        Font headerFont = workbook.createFont();
        headerFont.setFontName(FONT_NAME);
        headerFont.setFontHeightInPoints((short) 11);
        headerFont.setBold(true);

        CellStyle left = buildBaseHeaderStyle(workbook, headerFont, HorizontalAlignment.LEFT);
        CellStyle center = buildBaseHeaderStyle(workbook, headerFont, HorizontalAlignment.CENTER);
        CellStyle right = buildBaseHeaderStyle(workbook, headerFont, HorizontalAlignment.RIGHT);

        CellStyle[] styles = new CellStyle[HEADERS.size()];
        for (int col = 0; col < HEADERS.size(); col++) {
            styles[col] =
                    switch (col) {
                        case 0, 3 -> center;
                        case 7 -> right;
                        default -> left;
                    };
        }
        return styles;
    }

    /** 创建单种对齐方式的表头单元格样式。 */
    private CellStyle buildBaseHeaderStyle(
            XSSFWorkbook workbook, Font font, HorizontalAlignment alignment) {
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setAlignment(alignment);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        applyThinBorders(style);
        return style;
    }

    /** 构建数据行常用样式集合。 */
    private RowStyles createRowStyles(XSSFWorkbook workbook, DataFormat dataFormat) {
        Font bodyFont = workbook.createFont();
        bodyFont.setFontName(FONT_NAME);
        bodyFont.setFontHeightInPoints((short) 10);

        CellStyle seqStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.CENTER, false);
        seqStyle.setDataFormat(dataFormat.getFormat("0"));

        CellStyle leftStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.LEFT, false);
        CellStyle wrapLeftStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.LEFT, true);

        CellStyle codeTextStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.LEFT, false);
        codeTextStyle.setDataFormat(dataFormat.getFormat("@"));

        CellStyle centerStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.CENTER, false);

        CellStyle amountStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.RIGHT, false);
        amountStyle.setDataFormat(dataFormat.getFormat("0.00"));

        CellStyle rightTextStyle = buildBaseBodyStyle(workbook, bodyFont, HorizontalAlignment.RIGHT, false);

        return new RowStyles(
                seqStyle, leftStyle, wrapLeftStyle, codeTextStyle, centerStyle, amountStyle, rightTextStyle);
    }

    /** 创建数据单元格基础样式。 */
    private CellStyle buildBaseBodyStyle(
            XSSFWorkbook workbook, Font font, HorizontalAlignment alignment, boolean wrapText) {
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setAlignment(alignment);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(wrapText);
        applyThinBorders(style);
        return style;
    }

    /** 为单元格样式设置四边细框。 */
    private void applyThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    /** 基于纯字符显示宽度设置列宽（不调用 autoSizeColumn，避免无头 Linux 缺 AWT 字体报错）。 */
    private void applyColumnWidths(Sheet sheet, int[] maxCharWidths) {
        for (int col = 0; col < HEADERS.size(); col++) {
            int clamped = Math.max(MIN_COL_WIDTHS[col], Math.min(MAX_COL_WIDTHS[col], maxCharWidths[col]));
            sheet.setColumnWidth(col, (clamped + 4) * 256);
        }
    }

    /** 更新指定列的最大显示宽度记录。 */
    private void recordWidth(int[] maxCharWidths, int col, String value) {
        int width = estimateDisplayWidth(value);
        if (width > maxCharWidths[col]) {
            maxCharWidths[col] = width;
        }
    }

    /** 估算字符串显示宽度（非 ASCII 字符按宽 2 计算，ASCII 字符按宽 1 计算）。 */
    private int estimateDisplayWidth(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            width += ch > 127 ? 2 : 1;
        }
        return width;
    }

    /** 空或空白字符串统一回退为 {@code "-"}。 */
    private String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value.trim();
    }

    /** 数据行复用样式集合。 */
    private record RowStyles(
            CellStyle seqStyle,
            CellStyle leftStyle,
            CellStyle wrapLeftStyle,
            CellStyle codeTextStyle,
            CellStyle centerStyle,
            CellStyle amountStyle,
            CellStyle rightTextStyle) {}
}
