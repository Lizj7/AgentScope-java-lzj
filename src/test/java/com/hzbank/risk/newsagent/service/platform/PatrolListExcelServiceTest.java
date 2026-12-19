package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolCustomersEntity;
import com.hzbank.risk.newsagent.enums.DocCenterMediaTypeEnum;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link PatrolListExcelService} 生成的排查名单 `.xlsx` 与分析报告 PDF「三、排查名单」列定义完全一致，
 * 并验证 {@link DocCenterMediaTypeEnum} 已支持 `.xlsx` 在线预览映射。
 */
class PatrolListExcelServiceTest {

    @Test
    void rendersPatrolListExcelMatchingPdfColumnsAndFormats() throws Exception {
        PatrolListExcelService service = new PatrolListExcelService();

        BsgNewsPatrolCustomersEntity first = new BsgNewsPatrolCustomersEntity();
        first.setCustomerCode("00100001");
        first.setCustomerName("杭州某航运物流有限公司");
        first.setConductionType("直接");
        first.setBizLine("公司金融");
        first.setNodeName("总行营业部");
        first.setTeamName("大客户团队");
        first.setBusiType("流动资金贷款");
        first.setUsedAmt(new BigDecimal("12500.5"));
        first.setGuarMode("抵押");

        BsgNewsPatrolCustomersEntity second = new BsgNewsPatrolCustomersEntity();
        second.setCustomerCode("  ");
        second.setCustomerName(null);
        second.setUsedAmtStr("88.1");

        BsgNewsPatrolCustomersEntity third = new BsgNewsPatrolCustomersEntity();
        third.setCustomerCode("00100003");
        third.setUsedAmtStr("待核实");

        byte[] bytes = service.renderPatrolListExcel(List.of(first, second, third));
        assertTrue(bytes.length > 0);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("排查名单");
            assertNotNull(sheet);
            assertEquals(1, sheet.getPaneInformation().getHorizontalSplitPosition());

            Row header = sheet.getRow(0);
            List<String> actualHeaders = new ArrayList<>();
            for (int c = 0; c < header.getLastCellNum(); c++) {
                actualHeaders.add(header.getCell(c).getStringCellValue());
            }
            assertEquals(
                    List.of("序号", "客户名称", "客户号", "传导类型", "条线", "所属机构", "业务品种", "用信余额", "担保方式"),
                    actualHeaders);

            Row row1 = sheet.getRow(1);
            assertEquals(CellType.NUMERIC, row1.getCell(0).getCellType());
            assertEquals(1d, row1.getCell(0).getNumericCellValue());
            assertEquals("杭州某航运物流有限公司", row1.getCell(1).getStringCellValue());
            Cell codeCell = row1.getCell(2);
            assertEquals(CellType.STRING, codeCell.getCellType());
            assertEquals("00100001", codeCell.getStringCellValue());
            assertEquals("@", codeCell.getCellStyle().getDataFormatString());
            assertEquals("直接", row1.getCell(3).getStringCellValue());
            assertEquals("公司金融", row1.getCell(4).getStringCellValue());
            assertEquals("总行营业部", row1.getCell(5).getStringCellValue());
            assertFalse(row1.getCell(5).getStringCellValue().contains("大客户团队"));
            assertEquals("流动资金贷款", row1.getCell(6).getStringCellValue());
            assertEquals(CellType.NUMERIC, row1.getCell(7).getCellType());
            assertEquals(12500.50d, row1.getCell(7).getNumericCellValue(), 0.0001d);
            assertEquals("0.00", row1.getCell(7).getCellStyle().getDataFormatString());
            assertEquals("抵押", row1.getCell(8).getStringCellValue());

            Row row2 = sheet.getRow(2);
            assertEquals(2d, row2.getCell(0).getNumericCellValue());
            assertEquals("-", row2.getCell(1).getStringCellValue());
            assertEquals("-", row2.getCell(2).getStringCellValue());
            assertEquals("-", row2.getCell(3).getStringCellValue());
            assertEquals("-", row2.getCell(4).getStringCellValue());
            assertEquals("-", row2.getCell(5).getStringCellValue());
            assertEquals("-", row2.getCell(6).getStringCellValue());
            assertEquals(CellType.NUMERIC, row2.getCell(7).getCellType());
            assertEquals(88.10d, row2.getCell(7).getNumericCellValue(), 0.0001d);
            assertEquals("-", row2.getCell(8).getStringCellValue());

            Row row3 = sheet.getRow(3);
            assertEquals(3d, row3.getCell(0).getNumericCellValue());
            assertEquals(CellType.STRING, row3.getCell(7).getCellType());
            assertEquals("待核实", row3.getCell(7).getStringCellValue());
        }
    }

    @Test
    void rendersHeaderOnlyWorkbookForEmptyOrNullCustomers() throws Exception {
        PatrolListExcelService service = new PatrolListExcelService();

        for (List<BsgNewsPatrolCustomersEntity> input : List.<List<BsgNewsPatrolCustomersEntity>>of(List.of())) {
            byte[] bytes = service.renderPatrolListExcel(input);
            verifyEmptyWorkbook(bytes);
        }
        verifyEmptyWorkbook(service.renderPatrolListExcel(null));
    }

    @Test
    void docCenterMediaTypeEnumSupportsXlsx() {
        DocCenterMediaTypeEnum mediaType = DocCenterMediaTypeEnum.fromExt("xlsx");
        assertEquals(DocCenterMediaTypeEnum.XLSX, mediaType);
        assertEquals("s", mediaType.getMediaType());
        assertTrue(DocCenterMediaTypeEnum.isSupported("xlsx"));
    }

    private void verifyEmptyWorkbook(byte[] bytes) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("排查名单");
            assertNotNull(sheet);
            assertEquals(0, sheet.getLastRowNum());
            Row header = sheet.getRow(0);
            assertEquals(9, header.getLastCellNum());
            assertEquals("序号", header.getCell(0).getStringCellValue());
            assertEquals("担保方式", header.getCell(8).getStringCellValue());
        }
    }
}
