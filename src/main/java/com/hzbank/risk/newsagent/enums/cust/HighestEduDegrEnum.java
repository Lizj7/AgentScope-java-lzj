package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 最高学历
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum HighestEduDegrEnum {

    /**
     * 硕士研究生
     */
    HIGHEST_EDU_DEGR_01("01", "硕士研究生"),
    /**
     * 研究生
     */
    HIGHEST_EDU_DEGR_012("012", "研究生"),
    /**
     * 博士研究生
     */
    HIGHEST_EDU_DEGR_02("02", "博士研究生"),
    /**
     * 大学本科
     */
    HIGHEST_EDU_DEGR_03("03", "大学本科"),
    /**
     * 大学专科
     */
    HIGHEST_EDU_DEGR_04("04", "大学专科"),
    /**
     * 中职中专
     */
    HIGHEST_EDU_DEGR_05("05", "中职中专"),
    /**
     * 技校
     */
    HIGHEST_EDU_DEGR_06("06", "技校"),
    /**
     * 高中
     */
    HIGHEST_EDU_DEGR_07("07", "高中"),
    /**
     * 初中
     */
    HIGHEST_EDU_DEGR_08("08", "初中"),
    /**
     * 小学
     */
    HIGHEST_EDU_DEGR_09("09", "小学"),
    /**
     * 小学以下
     */
    HIGHEST_EDU_DEGR_10("10", "小学以下"),
    /**
     * 未知
     */
    HIGHEST_EDU_DEGR_99("99", "未知");

    private final String highestEduDegr;

    private final String highestEduDegrCn;

    HighestEduDegrEnum(String highestEduDegr, String highestEduDegrCn) {
        this.highestEduDegr = highestEduDegr;
        this.highestEduDegrCn = highestEduDegrCn;
    }

    public static HighestEduDegrEnum getByHighestEduDegr(String highestEduDegr) {
        return Stream.of(HighestEduDegrEnum.values())
                .filter(highestEduDegrEnum -> StrUtil.equals(highestEduDegrEnum.highestEduDegr, highestEduDegr))
                .findAny().orElse(null);
    }

    public static String getHighestEduDegrCn(String highestEduDegr) {
        HighestEduDegrEnum highestEduDegrEnum = getByHighestEduDegr(highestEduDegr);
        return Objects.isNull(highestEduDegrEnum) ? null : highestEduDegrEnum.highestEduDegrCn;
    }

    public String getHighestEduDegr() {
        return highestEduDegr;
    }

    public String getHighestEduDegrCn() {
        return highestEduDegrCn;
    }
}
