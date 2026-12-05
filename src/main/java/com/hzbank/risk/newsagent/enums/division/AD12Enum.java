package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 天津市
 *
 * @Author liumin
 */
public enum AD12Enum {

    /**
     * 行政区划 - 天津市
     */
    AD_120000("120000", "天津市", null),
    AD_120100("120100", "市辖区", "120000"),
    AD_120101("120101", "和平区", "120100"),
    AD_120102("120102", "河东区", "120100"),
    AD_120103("120103", "河西区", "120100"),
    AD_120104("120104", "南开区", "120100"),
    AD_120105("120105", "河北区", "120100"),
    AD_120106("120106", "红桥区", "120100"),
    AD_120110("120110", "东丽区", "120100"),
    AD_120111("120111", "西青区", "120100"),
    AD_120112("120112", "津南区", "120100"),
    AD_120113("120113", "北辰区", "120100"),
    AD_120114("120114", "武清区", "120100"),
    AD_120115("120115", "宝坻区", "120100"),
    AD_120116("120116", "滨海新区", "120100"),
    AD_120118("120118", "静海区", "120100"),
    AD_120200("120200", "县", "120000"),
    AD_120221("120221", "宁河县", "120200"),
    AD_120223("120223", "静海县", "120200"),
    AD_120225("120225", "蓟县", "120200"),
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

    AD12Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD12Enum ad12Enum = Stream.of(AD12Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad12Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad12Enum.sortName);
        selectDTO.setFatherSort(ad12Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD12Enum ad12Enum = Stream.of(AD12Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad12Enum)) {
            return null;
        }
        return ad12Enum.sortName;
    }
}
