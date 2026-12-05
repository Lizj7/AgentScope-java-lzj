package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 客户类型
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum CustTypeEnum {

    /**
     * 个人客户
     */
    CUST_TYPE_00("00", "个人客户", "01"),
    /**
     * 对公客户
     */
    CUST_TYPE_01("01", "对公客户", "02"),
    /**
     * 同业客户
     */
    CUST_TYPE_02("02", "同业客户", "02"),
    /**
     * 客户群客户
     */
    CUST_TYPE_03("03", "客户群客户", "00"),
    /**
     * 内部机构客户，客户号为机构名称
     */
    CUST_TYPE_04("04", "内部机构客户，客户号为机构名称", "00"),
    /**
     * 弱个人客户
     */
    CUST_TYPE_05("05", "弱个人客户", "01"),
    /**
     * 弱对公客户
     */
    CUST_TYPE_06("06", "弱对公客户", "02"),
    /**
     * 弱同业客户
     */
    CUST_TYPE_07("07", "弱同业客户", "02"),
    /**
     * 国家城市区域客户
     */
    CUST_TYPE_08("08", "国家城市区域客户", "00"),
    /**
     * 弱海外同业客户
     */
    CUST_TYPE_09("09", "弱海外同业客户", "02"),
    ;

    private final String custType;

    private final String custTypeCn;

    /**
     * 粗粒度客户类型
     */
    private final String coarseGrainedCustType;

    CustTypeEnum(String custType, String custTypeCn, String coarseGrainedCustType) {
        this.custType = custType;
        this.custTypeCn = custTypeCn;
        this.coarseGrainedCustType = coarseGrainedCustType;
    }

    public static CustTypeEnum getByCustType(String custType) {
        return Stream.of(CustTypeEnum.values()).filter(custTypeEnum -> StrUtil.equals(custTypeEnum.custType, custType))
                .findAny().orElse(null);
    }

    public static String getCustTypeCn(String custType) {
        CustTypeEnum custTypeEnum = getByCustType(custType);
        return Objects.isNull(custTypeEnum) ? null : custTypeEnum.custTypeCn;
    }

    public static boolean isCustType00(String custType) {
        return StrUtil.equals(CUST_TYPE_00.getCustType(), custType);
    }

    public static boolean isCustType01(String custType) {
        return StrUtil.equals(CUST_TYPE_01.getCustType(), custType);
    }

    public static boolean isCustType02(String custType) {
        return StrUtil.equals(CUST_TYPE_02.getCustType(), custType);
    }

    public static boolean isCustType03(String custType) {
        return StrUtil.equals(CUST_TYPE_03.getCustType(), custType);
    }

    public static boolean isCustType04(String custType) {
        return StrUtil.equals(CUST_TYPE_04.getCustType(), custType);
    }

    public static boolean isCustType05(String custType) {
        return StrUtil.equals(CUST_TYPE_05.getCustType(), custType);
    }

    public static boolean isCustType06(String custType) {
        return StrUtil.equals(CUST_TYPE_06.getCustType(), custType);
    }

    public static boolean isCustType07(String custType) {
        return StrUtil.equals(CUST_TYPE_07.getCustType(), custType);
    }

    public static boolean isCustType08(String custType) {
        return StrUtil.equals(CUST_TYPE_08.getCustType(), custType);
    }

    public static boolean isCustType09(String custType) {
        return StrUtil.equals(CUST_TYPE_09.getCustType(), custType);
    }

    public static boolean nonCustType00(String custType) {
        return !isCustType00(custType);
    }

    public static boolean nonCustType01(String custType) {
        return !isCustType01(custType);
    }

    public static boolean nonCustType02(String custType) {
        return !isCustType02(custType);
    }

    public static boolean nonCustType03(String custType) {
        return !isCustType03(custType);
    }

    public static boolean nonCustType04(String custType) {
        return !isCustType04(custType);
    }

    public static boolean nonCustType05(String custType) {
        return !isCustType05(custType);
    }

    public static boolean nonCustType06(String custType) {
        return !isCustType06(custType);
    }

    public static boolean nonCustType07(String custType) {
        return !isCustType07(custType);
    }

    public static boolean nonCustType08(String custType) {
        return !isCustType08(custType);
    }

    public static boolean nonCustType09(String custType) {
        return !isCustType09(custType);
    }

    /**
     * 判断是否是对公客户
     *
     * @param custType 客户类型
     * @return 返回
     */
    public static boolean isCompanyCust(String custType) {
        if (StrUtil.isBlank(custType)) {
            return false;
        }
        return isCustType01(custType) || isCustType02(custType) || isCustType06(custType) || isCustType07(custType)
                || isCustType09(custType);
    }

    /**
     * 判断是否是同业客户
     *
     * @param custType 客户类型
     * @return 返回
     */
    public static boolean isInterbankCust(String custType) {
        if (StrUtil.isBlank(custType)) {
            return false;
        }
        return isCustType02(custType) || isCustType07(custType) || isCustType09(custType);
    }

    /**
     * 判断是否是个人客户
     *
     * @param custType 客户类型
     * @return 返回
     */
    public static boolean isPersonalCust(String custType) {
        if (StrUtil.isBlank(custType)) {
            return false;
        }
        return isCustType00(custType) || isCustType05(custType);
    }

    public String getCustType() {
        return custType;
    }

    public String getCustTypeCn() {
        return custTypeCn;
    }

    public String getCoarseGrainedCustType() {
        return coarseGrainedCustType;
    }
}
