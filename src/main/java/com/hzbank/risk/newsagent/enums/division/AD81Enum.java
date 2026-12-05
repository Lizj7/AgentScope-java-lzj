package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 香港特别行政区
 *
 * @Author liumin
 */
public enum AD81Enum {

    /**
     * 行政区划 - 香港特别行政区
     */
    AD_810000("810000", "香港特别行政区", null),
    AD_810100("810100", "香港", "810000"),
    AD_810101("810101", "香港", "810100"),
    ;

    private String sortNo;

    private String sortName;

    private String fatherSort;

    public String getSortNo() {
        return sortNo;
    }

    public String getSortName() {
        return sortName;
    }

    public String getFatherSort() {
        return fatherSort;
    }

    AD81Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD81Enum ad81Enum = Stream.of(AD81Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad81Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad81Enum.sortName);
        selectDTO.setFatherSort(ad81Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD81Enum ad81Enum = Stream.of(AD81Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad81Enum)) {
            return null;
        }
        return ad81Enum.sortName;
    }
}
