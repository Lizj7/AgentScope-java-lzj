package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 海南省
 *
 * @Author liumin
 */
public enum AD46Enum {

    /**
     * 行政区划 - 海南省
     */
    AD_460000("460000", "海南省", null),
    AD_460100("460100", "海口市", "460000"),
    AD_460101("460101", "市辖区", "460100"),
    AD_460105("460105", "秀英区", "460100"),
    AD_460106("460106", "龙华区", "460100"),
    AD_460107("460107", "琼山区", "460100"),
    AD_460108("460108", "美兰区", "460100"),
    AD_460200("460200", "三亚市", "460000"),
    AD_460201("460201", "市辖区", "460200"),
    AD_460202("460202", "海棠区", "460200"),
    AD_460203("460203", "吉阳区", "460200"),
    AD_460204("460204", "天涯区", "460200"),
    AD_460205("460205", "崖州区", "460200"),
    AD_460300("460300", "三沙市", "460000"),
    AD_469000("469000", "省直辖县级行政区划", "460000"),
    AD_469001("469001", "五指山市", "469000"),
    AD_469002("469002", "琼海市", "469000"),
    AD_469003("469003", "儋州市", "469000"),
    AD_469005("469005", "文昌市", "469000"),
    AD_469006("469006", "万宁市", "469000"),
    AD_469007("469007", "东方市", "469000"),
    AD_469021("469021", "定安县", "469000"),
    AD_469022("469022", "屯昌县", "469000"),
    AD_469023("469023", "澄迈县", "469000"),
    AD_469024("469024", "临高县", "469000"),
    AD_469025("469025", "白沙黎族自治县", "469000"),
    AD_469026("469026", "昌江黎族自治县", "469000"),
    AD_469027("469027", "乐东黎族自治县", "469000"),
    AD_469028("469028", "陵水黎族自治县", "469000"),
    AD_469029("469029", "保亭黎族苗族自治县", "469000"),
    AD_469030("469030", "琼中黎族苗族自治县", "469000"),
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

    AD46Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD46Enum ad46Enum = Stream.of(AD46Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad46Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad46Enum.sortName);
        selectDTO.setFatherSort(ad46Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD46Enum ad46Enum = Stream.of(AD46Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad46Enum)) {
            return null;
        }
        return ad46Enum.sortName;
    }
}
