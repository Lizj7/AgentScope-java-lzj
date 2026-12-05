package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 重庆市
 *
 * @Author liumin
 */
public enum AD50Enum {

    /**
     * 行政区划 - 重庆市
     */
    AD_500000("500000", "重庆市", null),
    AD_500100("500100", "市辖区", "500000"),
    AD_500101("500101", "万州区", "500100"),
    AD_500102("500102", "涪陵区", "500100"),
    AD_500103("500103", "渝中区", "500100"),
    AD_500104("500104", "大渡口区", "500100"),
    AD_500105("500105", "江北区", "500100"),
    AD_500106("500106", "沙坪坝区", "500100"),
    AD_500107("500107", "九龙坡区", "500100"),
    AD_500108("500108", "南岸区", "500100"),
    AD_500109("500109", "北碚区", "500100"),
    AD_500110("500110", "綦江区", "500100"),
    AD_500111("500111", "大足区", "500100"),
    AD_500112("500112", "渝北区", "500100"),
    AD_500113("500113", "巴南区", "500100"),
    AD_500114("500114", "黔江区", "500100"),
    AD_500115("500115", "长寿区", "500100"),
    AD_500116("500116", "江津区", "500100"),
    AD_500117("500117", "合川区", "500100"),
    AD_500118("500118", "永川区", "500100"),
    AD_500119("500119", "南川区", "500100"),
    AD_500120("500120", "璧山区", "500100"),
    AD_500151("500151", "铜梁区", "500100"),
    AD_500200("500200", "县", "500000"),
    AD_500223("500223", "潼南县", "500200"),
    AD_500226("500226", "荣昌县", "500200"),
    AD_500228("500228", "梁平县", "500200"),
    AD_500229("500229", "城口县", "500200"),
    AD_500230("500230", "丰都县", "500200"),
    AD_500231("500231", "垫江县", "500200"),
    AD_500232("500232", "武隆县", "500200"),
    AD_500233("500233", "忠县", "500200"),
    AD_500234("500234", "开县", "500200"),
    AD_500235("500235", "云阳县", "500200"),
    AD_500236("500236", "奉节县", "500200"),
    AD_500237("500237", "巫山县", "500200"),
    AD_500238("500238", "巫溪县", "500200"),
    AD_500240("500240", "石柱土家族自治县", "500200"),
    AD_500241("500241", "秀山土家族苗族自治县", "500200"),
    AD_500242("500242", "酉阳土家族苗族自治县", "500200"),
    AD_500243("500243", "彭水苗族土家族自治县", "500200"),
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

    AD50Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD50Enum ad50Enum = Stream.of(AD50Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad50Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad50Enum.sortName);
        selectDTO.setFatherSort(ad50Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD50Enum ad50Enum = Stream.of(AD50Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad50Enum)) {
            return null;
        }
        return ad50Enum.sortName;
    }
}
