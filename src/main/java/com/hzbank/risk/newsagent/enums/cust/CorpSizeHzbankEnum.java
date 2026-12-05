package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 企业规模（本行）
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum CorpSizeHzbankEnum {

    /**
     * 大型企业
     */
    CORP_SIZE_HZBANK_1("1", "大型企业"),
    /**
     * 大中型企业
     */
    CORP_SIZE_HZBANK_2("2", "大中型企业"),
    /**
     * 中型企业
     */
    CORP_SIZE_HZBANK_3("3", "中型企业"),
    /**
     * 小型企业
     */
    CORP_SIZE_HZBANK_4("4", "小型企业"),
    /**
     * 其它
     */
    CORP_SIZE_HZBANK_9("9", "其它"),
    ;

    private final String corpSizeHzbank;

    private final String corpSizeHzbankCn;

    CorpSizeHzbankEnum(String corpSizeHzbank, String corpSizeHzbankCn) {
        this.corpSizeHzbank = corpSizeHzbank;
        this.corpSizeHzbankCn = corpSizeHzbankCn;
    }

    public static CorpSizeHzbankEnum getByCorpSizeHzbank(String corpSizeHzbank) {
        return Stream.of(CorpSizeHzbankEnum.values())
                .filter(corpSizeHzbankEnum -> StrUtil.equals(corpSizeHzbankEnum.corpSizeHzbank, corpSizeHzbank))
                .findAny().orElse(null);
    }

    public static String getCorpSizeHzbankCn(String corpSizeHzbank) {
        CorpSizeHzbankEnum corpSizeHzbankEnum = getByCorpSizeHzbank(corpSizeHzbank);
        return Objects.isNull(corpSizeHzbankEnum) ? null : corpSizeHzbankEnum.corpSizeHzbankCn;
    }

    public static boolean isCorpSizeHzbank1(String corpSizeHzbank) {
        return StrUtil.equals(CORP_SIZE_HZBANK_1.getCorpSizeHzbank(), corpSizeHzbank);
    }

    public static boolean isCorpSizeHzbank2(String corpSizeHzbank) {
        return StrUtil.equals(CORP_SIZE_HZBANK_2.getCorpSizeHzbank(), corpSizeHzbank);
    }

    public static boolean isCorpSizeHzbank3(String corpSizeHzbank) {
        return StrUtil.equals(CORP_SIZE_HZBANK_3.getCorpSizeHzbank(), corpSizeHzbank);
    }

    public static boolean isCorpSizeHzbank4(String corpSizeHzbank) {
        return StrUtil.equals(CORP_SIZE_HZBANK_4.getCorpSizeHzbank(), corpSizeHzbank);
    }

    public static boolean isCorpSizeHzbank9(String corpSizeHzbank) {
        return StrUtil.equals(CORP_SIZE_HZBANK_9.getCorpSizeHzbank(), corpSizeHzbank);
    }

    public static boolean nonCorpSizeHzbank1(String corpSizeHzbank) {
        return !isCorpSizeHzbank1(corpSizeHzbank);
    }

    public static boolean nonCorpSizeHzbank2(String corpSizeHzbank) {
        return !isCorpSizeHzbank2(corpSizeHzbank);
    }

    public static boolean nonCorpSizeHzbank3(String corpSizeHzbank) {
        return !isCorpSizeHzbank3(corpSizeHzbank);
    }

    public static boolean nonCorpSizeHzbank4(String corpSizeHzbank) {
        return !isCorpSizeHzbank4(corpSizeHzbank);
    }

    public static boolean nonCorpSizeHzbank9(String corpSizeHzbank) {
        return !isCorpSizeHzbank9(corpSizeHzbank);
    }

    public String getCorpSizeHzbank() {
        return corpSizeHzbank;
    }

    public String getCorpSizeHzbankCn() {
        return corpSizeHzbankCn;
    }
}
