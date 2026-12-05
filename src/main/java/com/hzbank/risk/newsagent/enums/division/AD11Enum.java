package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 北京市
 *
 * @Author liumin
 */
public enum AD11Enum {

    /**
     * 行政区划 - 北京市
     */
    AD_110000("110000", "北京市", null),
    AD_110100("110100", "市辖区", "110000"),
    AD_110101("110101", "东城区", "110100"),
    AD_110102("110102", "西城区", "110100"),
    AD_110105("110105", "朝阳区", "110100"),
    AD_110106("110106", "丰台区", "110100"),
    AD_110107("110107", "石景山区", "110100"),
    AD_110108("110108", "海淀区", "110100"),
    AD_110109("110109", "门头沟区", "110100"),
    AD_110111("110111", "房山区", "110100"),
    AD_110112("110112", "通州区", "110100"),
    AD_110113("110113", "顺义区", "110100"),
    AD_110114("110114", "昌平区", "110100"),
    AD_110115("110115", "大兴区", "110100"),
    AD_110116("110116", "怀柔区", "110100"),
    AD_110117("110117", "平谷区", "110100"),
    AD_110200("110200", "县", "110000"),
    AD_110228("110228", "密云县", "110200"),
    AD_110229("110229", "延庆县", "110200"),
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

    AD11Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD11Enum ad11Enum = Stream.of(AD11Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad11Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad11Enum.sortName);
        selectDTO.setFatherSort(ad11Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD11Enum ad11Enum = Stream.of(AD11Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad11Enum)) {
            return null;
        }
        return ad11Enum.sortName;
    }
}
