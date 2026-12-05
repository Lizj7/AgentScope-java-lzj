package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 客户分配平台--变更场景
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum UpdateTypeEnum {

    /**
     * 新增
     */
    UPDATE_TYPE_1("1", "新增"),
    /**
     * 变更
     */
    UPDATE_TYPE_2("2", "变更"),
    /**
     * 新增/变更
     */
    UPDATE_TYPE_3("3", "新增/变更"),
    /**
     * 失效
     */
    UPDATE_TYPE_4("4", "失效"),
    /**
     * 释放至机构
     */
    UPDATE_TYPE_5("5", "释放至机构"),
    /**
     * 客户经理机构变更
     */
    UPDATE_TYPE_6("6", "客户经理机构变更"),
    ;

    private final String updateType;

    private final String updateTypeCn;

    UpdateTypeEnum(String updateType, String updateTypeCn) {
        this.updateType = updateType;
        this.updateTypeCn = updateTypeCn;
    }

    public static UpdateTypeEnum getByUpdateType(String updateType) {
        return Stream.of(UpdateTypeEnum.values())
                .filter(updateTypeEnum -> StrUtil.equals(updateTypeEnum.updateType, updateType))
                .findAny().orElse(null);
    }

    public static String getUpdateTypeCn(String updateType) {
        UpdateTypeEnum updateTypeEnum = getByUpdateType(updateType);
        return Objects.isNull(updateTypeEnum) ? null : updateTypeEnum.updateTypeCn;
    }

    public static boolean isUpdateType1(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_1.getUpdateType(), updateType);
    }

    public static boolean isUpdateType2(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_2.getUpdateType(), updateType);
    }

    public static boolean isUpdateType3(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_3.getUpdateType(), updateType);
    }

    public static boolean isUpdateType4(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_4.getUpdateType(), updateType);
    }

    public static boolean isUpdateType5(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_5.getUpdateType(), updateType);
    }

    public static boolean isUpdateType6(String updateType) {
        return StrUtil.equals(UPDATE_TYPE_6.getUpdateType(), updateType);
    }

    public static boolean nonUpdateType1(String updateType) {
        return !isUpdateType1(updateType);
    }

    public static boolean nonUpdateType2(String updateType) {
        return !isUpdateType2(updateType);
    }

    public static boolean nonUpdateType3(String updateType) {
        return !isUpdateType3(updateType);
    }

    public static boolean nonUpdateType4(String updateType) {
        return !isUpdateType4(updateType);
    }

    public static boolean nonUpdateType5(String updateType) {
        return !isUpdateType5(updateType);
    }

    public static boolean nonUpdateType6(String updateType) {
        return !isUpdateType6(updateType);
    }

    public String getUpdateType() {
        return updateType;
    }

    public String getUpdateTypeCn() {
        return updateTypeCn;
    }
}
