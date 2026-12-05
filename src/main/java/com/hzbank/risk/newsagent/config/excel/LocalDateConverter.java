package com.hzbank.risk.newsagent.config.excel;

import cn.hutool.core.util.StrUtil;
import com.alibaba.excel.converters.Converter;
import com.alibaba.excel.enums.CellDataTypeEnum;
import com.alibaba.excel.metadata.GlobalConfiguration;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.alibaba.excel.metadata.data.WriteCellData;
import com.alibaba.excel.metadata.property.ExcelContentProperty;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * @Author liumin
 */
@SuppressWarnings("unused")
public class LocalDateConverter implements Converter<LocalDate> {

    private final static DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern(DateTimeConstant.DATE_PATTERN);

    @Override
    public Class<LocalDate> supportJavaTypeKey() {
        return LocalDate.class;
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    @Override
    public LocalDate convertToJavaData(ReadCellData<?> readCellData, ExcelContentProperty excelContentProperty,
                                       GlobalConfiguration globalConfiguration) {
        String localDate = readCellData.getStringValue();
        if (StrUtil.isBlank(localDate)) {
            return null;
        }
        return LocalDate.parse(localDate, DATE_TIME_FORMATTER);
    }

    @Override
    public WriteCellData<LocalDate> convertToExcelData(LocalDate localDate, ExcelContentProperty excelContentProperty,
                                                       GlobalConfiguration globalConfiguration) {
        if (Objects.isNull(localDate)) {
            return new WriteCellData<>();
        }
        return new WriteCellData<>(localDate.format(DATE_TIME_FORMATTER));
    }

}
