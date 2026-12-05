package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 澳门特别行政区
 *
 * @Author liumin
 */
public enum AD82Enum {

    /**
     * 行政区划 - 澳门特别行政区
     */
    AD_820000("820000", "澳门特别行政区", null),
    AD_820100("820100", "澳门", "820000"),
    AD_820101("820101", "澳门", "820100"),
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

    AD82Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD82Enum ad82Enum = Stream.of(AD82Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad82Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad82Enum.sortName);
        selectDTO.setFatherSort(ad82Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD82Enum ad82Enum = Stream.of(AD82Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad82Enum)) {
            return null;
        }
        return ad82Enum.sortName;
    }
}
