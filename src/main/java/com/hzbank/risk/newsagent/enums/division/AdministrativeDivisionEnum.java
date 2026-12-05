package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

/**
 * 行政区划，按省级行政区划分枚举类
 *
 * @Author liumin
 */
@SuppressWarnings("unused")
public enum AdministrativeDivisionEnum {

    ;

    private static final int SIX = 6;

    public static SelectDTO getBySortNo(String sortNo) {
        if (StrUtil.isBlank(sortNo) || sortNo.length() != SIX) {
            return null;
        }
        return switch (sortNo.substring(0, 2)) {
            case "11" -> AD11Enum.getBySortNo(sortNo);
            case "12" -> AD12Enum.getBySortNo(sortNo);
            case "13" -> AD13Enum.getBySortNo(sortNo);
            case "14" -> AD14Enum.getBySortNo(sortNo);
            case "15" -> AD15Enum.getBySortNo(sortNo);
            case "21" -> AD21Enum.getBySortNo(sortNo);
            case "22" -> AD22Enum.getBySortNo(sortNo);
            case "23" -> AD23Enum.getBySortNo(sortNo);
            case "31" -> AD31Enum.getBySortNo(sortNo);
            case "32" -> AD32Enum.getBySortNo(sortNo);
            case "33" -> AD33Enum.getBySortNo(sortNo);
            case "34" -> AD34Enum.getBySortNo(sortNo);
            case "35" -> AD35Enum.getBySortNo(sortNo);
            case "36" -> AD36Enum.getBySortNo(sortNo);
            case "37" -> AD37Enum.getBySortNo(sortNo);
            case "41" -> AD41Enum.getBySortNo(sortNo);
            case "42" -> AD42Enum.getBySortNo(sortNo);
            case "43" -> AD43Enum.getBySortNo(sortNo);
            case "44" -> AD44Enum.getBySortNo(sortNo);
            case "45" -> AD45Enum.getBySortNo(sortNo);
            case "46" -> AD46Enum.getBySortNo(sortNo);
            case "50" -> AD50Enum.getBySortNo(sortNo);
            case "51" -> AD51Enum.getBySortNo(sortNo);
            case "52" -> AD52Enum.getBySortNo(sortNo);
            case "53" -> AD53Enum.getBySortNo(sortNo);
            case "54" -> AD54Enum.getBySortNo(sortNo);
            case "61" -> AD61Enum.getBySortNo(sortNo);
            case "62" -> AD62Enum.getBySortNo(sortNo);
            case "63" -> AD63Enum.getBySortNo(sortNo);
            case "64" -> AD64Enum.getBySortNo(sortNo);
            case "65" -> AD65Enum.getBySortNo(sortNo);
            case "71" -> AD71Enum.getBySortNo(sortNo);
            case "81" -> AD81Enum.getBySortNo(sortNo);
            case "82" -> AD82Enum.getBySortNo(sortNo);
            default -> null;
        };
    }

    public static String getSortName(String sortNo) {
        String sortType = sortNo.substring(0, 2);
        return switch (sortType) {
            case "11" -> AD11Enum.getSortName(sortNo);
            case "12" -> AD12Enum.getSortName(sortNo);
            case "13" -> AD13Enum.getSortName(sortNo);
            case "14" -> AD14Enum.getSortName(sortNo);
            case "15" -> AD15Enum.getSortName(sortNo);
            case "21" -> AD21Enum.getSortName(sortNo);
            case "22" -> AD22Enum.getSortName(sortNo);
            case "23" -> AD23Enum.getSortName(sortNo);
            case "31" -> AD31Enum.getSortName(sortNo);
            case "32" -> AD32Enum.getSortName(sortNo);
            case "33" -> AD33Enum.getSortName(sortNo);
            case "34" -> AD34Enum.getSortName(sortNo);
            case "35" -> AD35Enum.getSortName(sortNo);
            case "36" -> AD36Enum.getSortName(sortNo);
            case "37" -> AD37Enum.getSortName(sortNo);
            case "41" -> AD41Enum.getSortName(sortNo);
            case "42" -> AD42Enum.getSortName(sortNo);
            case "43" -> AD43Enum.getSortName(sortNo);
            case "44" -> AD44Enum.getSortName(sortNo);
            case "45" -> AD45Enum.getSortName(sortNo);
            case "46" -> AD46Enum.getSortName(sortNo);
            case "50" -> AD50Enum.getSortName(sortNo);
            case "51" -> AD51Enum.getSortName(sortNo);
            case "52" -> AD52Enum.getSortName(sortNo);
            case "53" -> AD53Enum.getSortName(sortNo);
            case "54" -> AD54Enum.getSortName(sortNo);
            case "61" -> AD61Enum.getSortName(sortNo);
            case "62" -> AD62Enum.getSortName(sortNo);
            case "63" -> AD63Enum.getSortName(sortNo);
            case "64" -> AD64Enum.getSortName(sortNo);
            case "65" -> AD65Enum.getSortName(sortNo);
            case "71" -> AD71Enum.getSortName(sortNo);
            case "81" -> AD81Enum.getSortName(sortNo);
            case "82" -> AD82Enum.getSortName(sortNo);
            default -> null;
        };
    }
}
