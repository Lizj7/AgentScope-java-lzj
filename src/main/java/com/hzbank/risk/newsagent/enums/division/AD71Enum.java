package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 台湾省
 *
 * @Author liumin
 */
public enum AD71Enum {

    /**
     * 行政区划 - 台湾省
     */
    AD_710000("710000", "台湾省", null),
    AD_710100("710100", "台湾", "710000"),
    AD_710101("710101", "台湾", "710100"),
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

    AD71Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD71Enum ad71Enum = Stream.of(AD71Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad71Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad71Enum.sortName);
        selectDTO.setFatherSort(ad71Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD71Enum ad71Enum = Stream.of(AD71Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad71Enum)) {
            return null;
        }
        return ad71Enum.sortName;
    }
}
