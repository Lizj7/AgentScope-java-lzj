package com.hzbank.risk.newsagent.config.excel;

import cn.hutool.core.util.StrUtil;
import com.alibaba.excel.converters.Converter;
import com.alibaba.excel.enums.CellDataTypeEnum;
import com.alibaba.excel.metadata.GlobalConfiguration;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.alibaba.excel.metadata.data.WriteCellData;
import com.alibaba.excel.metadata.property.ExcelContentProperty;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * @Author liumin
 */
@SuppressWarnings("unused")
public class LocalDateTimeConverter implements Converter<LocalDateTime> {

    private final static DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern(DateTimeConstant.DATE_TIME_PATTERN);

    @Override
    public Class supportJavaTypeKey() {
        return LocalDateTime.class;
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    @Override
    public LocalDateTime convertToJavaData(ReadCellData<?> readCellData, ExcelContentProperty excelContentProperty,
                                           GlobalConfiguration globalConfiguration) {
        String localDateTime = readCellData.getStringValue();
        if (StrUtil.isBlank(localDateTime)) {
            return null;
        }
        return LocalDateTime.parse(localDateTime, DATE_TIME_FORMATTER);
    }

    @Override
    public WriteCellData<LocalDateTime> convertToExcelData(LocalDateTime localDateTime, ExcelContentProperty excelContentProperty,
                                                           GlobalConfiguration globalConfiguration) {
        if (Objects.isNull(localDateTime)) {
            return new WriteCellData<>();
        }
        return new WriteCellData<>(localDateTime.format(DATE_TIME_FORMATTER));
    }

}
