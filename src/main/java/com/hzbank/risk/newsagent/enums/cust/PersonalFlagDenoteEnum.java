package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * 个人客户标识
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum PersonalFlagDenoteEnum {

    /**
     * 私人银行客户标志
     */
    FD_1("fd1", "私人银行", "IS_OR_NOT", true),
    /**
     * 代发工资客户标志
     */
    FD_2("fd2", "代发工资", "IS_OR_NOT", true),
    /**
     * 统发工资客户标志
     */
    FD_3("fd3", "统发工资", "IS_OR_NOT", true),
    /**
     * 个人网银客户标志
     */
    FD_4("fd4", "网银", "IS_OR_NOT", true),
    /**
     * 手机银行客户标志
     */
    FD_5("fd5", "手机银行", "IS_OR_NOT", true),
    /**
     * 电话银行标志
     */
    FD_6("fd6", "电话银行", "IS_OR_NOT", true),
    /**
     * 小企业忠实伙伴标志
     */
    FD_7("fd7", "高净值", "IS_OR_NOT", true),
    /**
     * 幸福赢家标志
     */
    FD_8("fd8", "幸福赢家", "IS_OR_NOT", true),
    /**
     * 贵宾卡标志
     */
    FD_9("fd9", "贵宾卡", "IS_OR_NOT", true),
    /**
     * 逾期客户标志
     */
    FD_10("fd10", "逾期", "IS_OR_NOT", true),
    /**
     * 不良客户标志
     */
    FD_11("fd11", "不良", "IS_OR_NOT", true),
    /**
     * 欠款客户标志
     */
    FD_12("fd12", "欠款", "IS_OR_NOT", true),
    /**
     * 欠息标志
     */
    FD_13("fd13", "欠息", "IS_OR_NOT", true),
    /**
     * 预警标志
     */
    FD_14("fd14", "预警", "IS_OR_NOT", true),
    /**
     * 潜力客户标志
     */
    FD_15("fd15", "潜力", "IS_OR_NOT", true),
    /**
     * 客户群标志
     */
    FD_16("fd16", "客户群", "IS_OR_NOT", true),
    /**
     * 薪喜计划客户标志
     */
    FD_17("fd17", "薪喜", "IS_OR_NOT", true),
    /**
     * 白名单标志
     */
    FD_18("fd18", "白名单", "IS_OR_NOT", true),
    /**
     * 黑名单标志
     */
    FD_19("fd19", "黑名单", "IS_OR_NOT", true),
    /**
     * 存款标志
     */
    FD_20("fd20", "存款", "IS_OR_NOT", true),
    /**
     * 贷款标志
     */
    FD_21("fd21", "贷款", "IS_OR_NOT", true),
    /**
     * 臻信卡客户标志
     */
    FD_22("fd22", "臻信卡客户", "IS_OR_NOT", true),
    /**
     * 交叉营销客户标志（废弃）
     */
    FD_23("fd23", "交叉营销客户", "IS_OR_NOT", false),
    /**
     * 幸福荟客户标志
     */
    FD_24("fd24", "幸福荟客户", "IS_OR_NOT", true),
    /**
     * 星火计划C标志
     */
    FD_25("fd25", "星火计划C", "IS_OR_NOT", true),
    /**
     * 外汇展期标志
     */
    FD_26("fd26", "外汇展期", "FOREX_DEFER_FLAG", true),
    /**
     * 备用
     */
    FD_27("fd27", "", "", false),
    /**
     * 备用
     */
    FD_28("fd28", "", "", false),
    /**
     * 备用
     */
    FD_29("fd29", "", "", false),
    /**
     * 备用
     */
    FD_30("fd30", "", "", false),
    /**
     * 备用
     */
    FD_31("fd31", "", "", false),
    /**
     * 备用
     */
    FD_32("fd32", "", "", false),
    /**
     * 备用
     */
    FD_33("fd33", "", "", false),
    /**
     * 备用
     */
    FD_34("fd34", "", "", false),
    /**
     * 备用
     */
    FD_35("fd35", "", "", false),
    /**
     * 理财子公司业务标志
     */
    FD_36("fd36", "理财子公司业务", "IS_OR_NOT", true),
    /**
     * 备用
     */
    FD_37("fd37", "", "", false),
    /**
     * 备用
     */
    FD_38("fd38", "", "", false),
    /**
     * 备用
     */
    FD_39("fd39", "", "", false),
    /**
     * 备用
     */
    FD_40("fd40", "", "", false),
    ;

    private final String fd;

    private final String fdCn;

    private final String topSort;

    private final boolean show;

    PersonalFlagDenoteEnum(String fd, String fdCn, String topSort, boolean show) {
        this.fd = fd;
        this.fdCn = fdCn;
        this.topSort = topSort;
        this.show = show;
    }

    public static PersonalFlagDenoteEnum getByFd(String fd) {
        return Stream.of(PersonalFlagDenoteEnum.values())
                .filter(flagDenoteEnum -> StrUtil.equals(flagDenoteEnum.fd, fd)).findAny()
                .orElse(null);
    }

    public static String getFdCn(String fd) {
        PersonalFlagDenoteEnum personalFlagDenoteEnum = getByFd(fd);
        return Objects.isNull(personalFlagDenoteEnum) ? null : personalFlagDenoteEnum.fdCn;
    }

    public static Map<String, String> translate(Map<String, String> fdMap) {
        PersonalFlagDenoteEnum personalFlagDenoteEnum;
        String sortName;
        Map<String, String> fdTranslateMap = MapUtil.newHashMap(), translationMap;
        for (Map.Entry<String, String> entry : fdMap.entrySet()) {
            personalFlagDenoteEnum = getByFd(entry.getKey());
            if (Objects.isNull(personalFlagDenoteEnum) || !personalFlagDenoteEnum.show || StrUtil.equals("0", entry.getValue())) {
                continue;
            }
            if (StrUtil.equals("IS_OR_NOT", personalFlagDenoteEnum.topSort)) {
                fdTranslateMap.put(personalFlagDenoteEnum.fd, personalFlagDenoteEnum.fdCn);
                continue;
            }
            sortName = TranslationFlagDenoteEnum.getSortNameByTopSortAndSortNo(personalFlagDenoteEnum.topSort,
                    entry.getValue());
            if (StrUtil.isNotBlank(sortName)) {
                fdTranslateMap.put(personalFlagDenoteEnum.fd, sortName);
            }
        }
        return fdTranslateMap;
    }

    public String getFd() {
        return fd;
    }

    public String getFdCn() {
        return fdCn;
    }

    public String getTopSort() {
        return topSort;
    }

    public boolean getShow() {
        return show;
    }
}
