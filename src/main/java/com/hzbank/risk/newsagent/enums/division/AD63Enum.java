package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 青海省
 *
 * @Author liumin
 */
public enum AD63Enum {

    /**
     * 行政区划 - 青海省
     */
    AD_630000("630000", "青海省", null),
    AD_630100("630100", "西宁市", "630000"),
    AD_630101("630101", "市辖区", "630100"),
    AD_630102("630102", "城东区", "630100"),
    AD_630103("630103", "城中区", "630100"),
    AD_630104("630104", "城西区", "630100"),
    AD_630105("630105", "城北区", "630100"),
    AD_630121("630121", "大通回族土族自治县", "630100"),
    AD_630122("630122", "湟中县", "630100"),
    AD_630123("630123", "湟源县", "630100"),
    AD_630200("630200", "海东市", "630000"),
    AD_630202("630202", "乐都区", "630200"),
    AD_630221("630221", "平安县", "630200"),
    AD_630222("630222", "民和回族土族自治县", "630200"),
    AD_630223("630223", "互助土族自治县", "630200"),
    AD_630224("630224", "化隆回族自治县", "630200"),
    AD_630225("630225", "循化撒拉族自治县", "630200"),
    AD_632200("632200", "海北藏族自治州", "630000"),
    AD_632221("632221", "门源回族自治县", "632200"),
    AD_632222("632222", "祁连县", "632200"),
    AD_632223("632223", "海晏县", "632200"),
    AD_632224("632224", "刚察县", "632200"),
    AD_632300("632300", "黄南藏族自治州", "630000"),
    AD_632321("632321", "同仁县", "632300"),
    AD_632322("632322", "尖扎县", "632300"),
    AD_632323("632323", "泽库县", "632300"),
    AD_632324("632324", "河南蒙古族自治县", "632300"),
    AD_632500("632500", "海南藏族自治州", "630000"),
    AD_632521("632521", "共和县", "632500"),
    AD_632522("632522", "同德县", "632500"),
    AD_632523("632523", "贵德县", "632500"),
    AD_632524("632524", "兴海县", "632500"),
    AD_632525("632525", "贵南县", "632500"),
    AD_632600("632600", "果洛藏族自治州", "630000"),
    AD_632621("632621", "玛沁县", "632600"),
    AD_632622("632622", "班玛县", "632600"),
    AD_632623("632623", "甘德县", "632600"),
    AD_632624("632624", "达日县", "632600"),
    AD_632625("632625", "久治县", "632600"),
    AD_632626("632626", "玛多县", "632600"),
    AD_632700("632700", "玉树藏族自治州", "630000"),
    AD_632701("632701", "玉树市", "632700"),
    AD_632722("632722", "杂多县", "632700"),
    AD_632723("632723", "称多县", "632700"),
    AD_632724("632724", "治多县", "632700"),
    AD_632725("632725", "囊谦县", "632700"),
    AD_632726("632726", "曲麻莱县", "632700"),
    AD_632800("632800", "海西蒙古族藏族自治州", "630000"),
    AD_632801("632801", "格尔木市", "632800"),
    AD_632802("632802", "德令哈市", "632800"),
    AD_632821("632821", "乌兰县", "632800"),
    AD_632822("632822", "都兰县", "632800"),
    AD_632823("632823", "天峻县", "632800"),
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

    AD63Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD63Enum ad63Enum = Stream.of(AD63Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad63Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad63Enum.sortName);
        selectDTO.setFatherSort(ad63Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD63Enum ad63Enum = Stream.of(AD63Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad63Enum)) {
            return null;
        }
        return ad63Enum.sortName;
    }
}
