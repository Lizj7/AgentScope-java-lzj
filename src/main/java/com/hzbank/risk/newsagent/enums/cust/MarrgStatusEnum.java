package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 婚姻状况
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum MarrgStatusEnum {

    /**
     * 女
     */
    MARRG_STATUS_1("1", "未婚"),
    /**
     * 已婚
     */
    MARRG_STATUS_2("2", "已婚"),
    /**
     * 丧偶
     */
    MARRG_STATUS_3("3", "丧偶"),
    /**
     * 离婚
     */
    MARRG_STATUS_4("4", "离婚"),
    /**
     * 其他
     */
    MARRG_STATUS_8("8", "其他"),
    /**
     * 未说明婚姻状况
     */
    MARRG_STATUS_9("9", "未说明婚姻状况");

    private final String marrgStatus;

    private final String marrgStatusCn;

    MarrgStatusEnum(String marrgStatus, String marrgStatusCn) {
        this.marrgStatus = marrgStatus;
        this.marrgStatusCn = marrgStatusCn;
    }

    public static MarrgStatusEnum getByMarrgStatus(String marrgStatus) {
        return Stream.of(MarrgStatusEnum.values())
                .filter(marrgStatusEnum -> StrUtil.equals(marrgStatusEnum.marrgStatus, marrgStatus))
                .findAny().orElse(null);
    }

    public static String getMarrgStatusCn(String marrgStatus) {
        MarrgStatusEnum marrgStatusEnum = getByMarrgStatus(marrgStatus);
        return Objects.isNull(marrgStatusEnum) ? null : marrgStatusEnum.marrgStatusCn;
    }

    public String getMarrgStatus() {
        return marrgStatus;
    }

    public String getMarrgStatusCn() {
        return marrgStatusCn;
    }
}
