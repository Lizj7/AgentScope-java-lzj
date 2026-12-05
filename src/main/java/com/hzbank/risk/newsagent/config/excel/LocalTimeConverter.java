package com.hzbank.risk.newsagent.config.excel;

import cn.hutool.core.util.StrUtil;
import com.alibaba.excel.converters.Converter;
import com.alibaba.excel.enums.CellDataTypeEnum;
import com.alibaba.excel.metadata.GlobalConfiguration;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.alibaba.excel.metadata.data.WriteCellData;
import com.alibaba.excel.metadata.property.ExcelContentProperty;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * @author yf014
 */
public final class LocalTimeConverter implements Converter<LocalTime> {

    private final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DateTimeConstant.TIME_PATTERN);

    @Override
    public Class<?> supportJavaTypeKey() {
        return LocalTime.class;
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    @Override
    public LocalTime convertToJavaData(ReadCellData<?> readCellData, ExcelContentProperty excelContentProperty,
                                       GlobalConfiguration globalConfiguration) {
        String localTime = readCellData.getStringValue();
        if (StrUtil.isBlank(localTime)) {
            return null;
        }
        return LocalTime.parse(localTime, DATE_TIME_FORMATTER);
    }

    @Override
    public WriteCellData<LocalTime> convertToExcelData(LocalTime localTime, ExcelContentProperty excelContentProperty,
                                                       GlobalConfiguration globalConfiguration) {
        if (Objects.isNull(localTime)) {
            return new WriteCellData<>();
        }
        return new WriteCellData<>(localTime.format(DATE_TIME_FORMATTER));
    }

}