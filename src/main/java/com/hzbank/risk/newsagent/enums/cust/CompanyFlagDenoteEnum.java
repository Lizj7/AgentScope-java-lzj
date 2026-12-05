package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * 对公客户标识
 *
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public enum CompanyFlagDenoteEnum {

    /**
     * 起飞计划标志
     */
    FD_1("fd1", "起飞", "CORP_CUST_FLAG_QF", true, false),
    /**
     * 招标客户标志
     */
    FD_2("fd2", "招标", "IS_OR_NOT", true, false),
    /**
     * 卓越计划标志
     */
    FD_3("fd3", "卓越", "OUTSTANDING_CUST", true, false),
    /**
     * 钻石计划标志
     */
    FD_4("fd4", "钻石", "IS_OR_NOT", true, false),
    /**
     * 政府平台客户标志（废弃）
     */
    FD_5("fd5", "政府", "IS_OR_NOT", false, false),
    /**
     * 公司平台标志
     */
    FD_6("fd6", "公司", "CORPPLATFORM_CUST", true, false),
    /**
     * 小企业忠实伙伴标志
     */
    FD_7("fd7", "小企业忠实伙伴", "IS_OR_NOT", true, false),
    /**
     * 科技金融标志
     */
    FD_8("fd8", "科技金融", "SCIENCE_FINANCE", true, false),
    /**
     * 供应链金融标志
     */
    FD_9("fd9", "供应链金融", "IS_OR_NOT", true, false),
    /**
     * 逾期客户标志
     */
    FD_10("fd10", "逾期", "IS_OR_NOT", true, false),
    /**
     * 不良客户标志
     */
    FD_11("fd11", "不良", "IS_OR_NOT", true, false),
    /**
     * 网银标志
     */
    FD_12("fd12", "网银", "IS_OR_NOT", true, false),
    /**
     * 欠息标志
     */
    FD_13("fd13", "欠息", "IS_OR_NOT", true, false),
    /**
     * 预警标志
     */
    FD_14("fd14", "预警", "IS_OR_NOT", true, false),
    /**
     * 违约标志
     */
    FD_15("fd15", "违约", "IS_OR_NOT", true, false),
    /**
     * 存款标志
     */
    FD_16("fd16", "存款", "IS_OR_NOT", true, false),
    /**
     * 贷款标志
     */
    FD_17("fd17", "贷款", "IS_OR_NOT", true, false),
    /**
     * 双赢标志
     */
    FD_18("fd18", "双赢", "IS_OR_NOT", true, false),
    /**
     * 文创金融标志
     */
    FD_19("fd19", "文创金融", "CULTURE_CREATION", true, false),
    /**
     * 备用
     */
    FD_20("fd20", "", "", false, false),
    /**
     * 白名单标志
     */
    FD_21("fd21", "白名单", "IS_OR_NOT", true, false),
    /**
     * 黑名单标志
     */
    FD_22("fd22", "黑名单", "IS_OR_NOT", true, false),
    /**
     * 投融渠道标志（废弃）
     */
    FD_23("fd23", "投融渠道", "IS_OR_NOT", false, false),
    /**
     * 新三板标志
     */
    FD_24("fd24", "新三板", "CORP_CUST_FLAG_XSB", true, false),
    /**
     * 战略客户标志
     */
    FD_25("fd25", "战略客户", "STRATEGY_CUST", true, false),
    /**
     * 潜在战略客户标志
     */
    FD_26("fd26", "潜在战略客户", "IS_OR_NOT", true, false),
    /**
     * 重点客户标志
     */
    FD_27("fd27", "公司重点客群", "IMPORTANT_CUST", true, false),
    /**
     * 基础客户标志
     */
    FD_28("fd28", "基础客户", "IS_OR_NOT", true, false),
    /**
     * 进出口客户标识
     */
    FD_29("fd29", "进出口", "IS_OR_NOT", true, false),
    /**
     * 备用
     */
    FD_30("fd30", "", "", false, false),
    /**
     * 备用
     */
    FD_31("fd31", "", "", false, false),
    /**
     * 金牛客户标识
     */
    FD_32("fd32", "金牛客户", "CTAG_APPLY_TAG_TYPE", true, false),
    /**
     * 对公客户标识
     */
    FD_33("fd33", "对公客户标识", "CORP_CUST_FLAG", true, true),
    /**
     * 星火计划标识
     */
    FD_34("fd34", "星火计划", "CORP_CUST_FLAG_XH", true, false),
    /**
     * 公司重点营销行业一级行业标识
     */
    FD_35("fd35", "公司重点营销行业", "CORP_MARKET_BUSITYPE", true, false),
    /**
     * 公司重点营销行业二级行业标识
     */
    FD_36("fd36", "公司重点营销行业", "CORP_MARKET_BUSITYPE", true, false),
    /**
     * 公司重点营销行业三级行业标识
     */
    FD_37("fd37", "公司重点营销行业", "CORP_MARKET_BUSITYPE", true, false),
    /**
     * 公司重点营销行业四级行业标识
     */
    FD_38("fd38", "公司重点营销行业", "CORP_MARKET_BUSITYPE", true, false),
    /**
     * 高新技术企业标识
     */
    FD_39("fd39", "高新技术企业", "IS_OR_NOT", true, false),
    /**
     * 无贷户标记标识
     */
    FD_40("fd40", "无贷户标记", "NOLOAN_CUST_FLAG", true, false),
    /**
     * 外汇展业标识
     */
    FD_41("fd41", "外汇展业", "FOREX_DEFER_FLAG", true, false),
    /**
     * 房产开发企业标识
     */
    FD_42("fd42", "房产开发企业", "IS_OR_NOT", true, false),
    /**
     * 国企详情标识
     */
    FD_43("fd43", "国企详情", "SOE_DESC", true, false),
    /**
     * 行政事业单位标识
     */
    FD_44("fd44", "行政事业单位", "IS_OR_NOT", true, false),
    /**
     * 异地信贷客户标识
     */
    FD_45("fd45", "异地信贷客户", "IS_OR_NOT", true, false),
    /**
     * 无实际控制人标识
     */
    FD_46("fd46", "无实际控制人", "IS_OR_NOT", true, false),
    /**
     * 备用
     */
    FD_47("fd47", "", "", false, false),
    /**
     * 备用
     */
    FD_48("fd48", "", "", false, false),
    /**
     * 备用
     */
    FD_49("fd49", "", "", false, false),
    /**
     * 备用
     */
    FD_50("fd50", "", "", false, false),
    ;

    /**
     * 不展示标签
     */
    public static final List<String> DO_NOT_DISPLAY = CollUtil.newArrayList("fd5", "fd20", "fd23", "fd30",
            "fd31", "fd35", "fd36", "fd37", "fd38", "fd47", "fd48", "fd49", "fd50");

    private final String fd;

    private final String fdCn;

    private final String topSort;

    private final boolean show;

    /**
     * 对公类客户旧标识体系与对公类客户新标识体系兼容标识
     */
    private final boolean bitwiseAnd;

    CompanyFlagDenoteEnum(String fd, String fdCn, String topSort, boolean show, boolean bitwiseAnd) {
        this.fd = fd;
        this.fdCn = fdCn;
        this.topSort = topSort;
        this.show = show;
        this.bitwiseAnd = bitwiseAnd;
    }

    public static CompanyFlagDenoteEnum getByFd(String fd) {
        return Stream.of(CompanyFlagDenoteEnum.values())
                .filter(flagDenoteEnum -> StrUtil.equals(flagDenoteEnum.fd, fd)).findAny()
                .orElse(null);
    }

    public static String getFdCn(String fd) {
        CompanyFlagDenoteEnum companyFlagDenoteEnum = getByFd(fd);
        return Objects.isNull(companyFlagDenoteEnum) ? null : companyFlagDenoteEnum.fdCn;
    }

    public static Map<String, String> translate(Map<String, String> fdMap) {
        CompanyFlagDenoteEnum companyFlagDenoteEnum;
        String sortName;
        Map<String, String> fdTranslateMap = MapUtil.newHashMap(), translationMap;
        for (Map.Entry<String, String> entry : fdMap.entrySet()) {
            if (DO_NOT_DISPLAY.contains(entry.getKey())) {
                continue;
            }
            companyFlagDenoteEnum = getByFd(entry.getKey());
            if (Objects.isNull(companyFlagDenoteEnum) || !companyFlagDenoteEnum.show
                    || StrUtil.equals(CommonConstant.CHAR_ZERO, entry.getValue())) {
                continue;
            }
            if (StrUtil.equals("IS_OR_NOT", companyFlagDenoteEnum.topSort)) {
                fdTranslateMap.put(companyFlagDenoteEnum.fd, companyFlagDenoteEnum.fdCn);
                continue;
            }
            if (companyFlagDenoteEnum.bitwiseAnd) {
                translationMap = TranslationFlagDenoteEnum.getByTopSort(companyFlagDenoteEnum.topSort);
                if (MapUtil.isEmpty(translationMap)) {
                    continue;
                }
                try {
                    int fdValue = Integer.parseInt(entry.getValue());
                    String sortNo = translationMap.keySet().stream().filter(s -> {
                        int key = Integer.parseInt(s);
                        return key == (key & fdValue);
                    }).findFirst().orElse(null);
                    if (StrUtil.isBlank(sortNo)) {
                        continue;
                    }
                    fdTranslateMap.put("fdc".concat(sortNo), translationMap.get(sortNo));
                } catch (Exception e) {
                    log.error("对公客户标志数据异常！", e);
                }
            } else {
                sortName = TranslationFlagDenoteEnum.getSortNameByTopSortAndSortNo(companyFlagDenoteEnum.topSort,
                        entry.getValue());
                if (StrUtil.isNotBlank(sortName)) {
                    fdTranslateMap.put(companyFlagDenoteEnum.fd, sortName);
                }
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

    public boolean getBitwiseAnd() {
        return bitwiseAnd;
    }
}
