package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 关联子类型
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum RelaSubTypeEnum {

    /**
     * 配偶
     */
    RELA_SUB_TYPE_A01("A01", "配偶"),
    /**
     * 子女
     */
    RELA_SUB_TYPE_A02("A02", "子女"),
    /**
     * 父母
     */
    RELA_SUB_TYPE_02("A03", "父母"),
    /**
     * 兄弟姐妹
     */
    RELA_SUB_TYPE_A04("A04", "兄弟姐妹"),
    /**
     * 公婆
     */
    RELA_SUB_TYPE_A05("A05", "公婆"),
    /**
     * 儿媳
     */
    RELA_SUB_TYPE_A06("A06", "儿媳"),
    /**
     * 儿媳
     */
    RELA_SUB_TYPE_A07("A07", "岳父母"),
    /**
     * 岳父母
     */
    RELA_SUB_TYPE_A08("A08", "女婿"),
    /**
     * 女婿
     */
    RELA_SUB_TYPE_A09("A09", "祖父母"),
    /**
     * 孙子女
     */
    RELA_SUB_TYPE_A10("A10", "孙子女"),
    /**
     * 外祖父母
     */
    RELA_SUB_TYPE_A11("A11", "外祖父母"),
    /**
     * 外孙子女
     */
    RELA_SUB_TYPE_A12("A12", "外孙子女"),
    /**
     * 其它亲属
     */
    RELA_SUB_TYPE_A99("A99", "其它亲属"),
    /**
     * 非亲属
     */
    RELA_SUB_TYPE_A100("A100", "非亲属"),
    /**
     * 同乡
     */
    RELA_SUB_TYPE_B01("B01", "同乡"),
    /**
     * 同学
     */
    RELA_SUB_TYPE_B02("B02", "同学"),
    /**
     * 师生
     */
    RELA_SUB_TYPE_B03("B03", "师生"),
    /**
     * 同事
     */
    RELA_SUB_TYPE_B04("B04", "同事"),
    /**
     * 邻居
     */
    RELA_SUB_TYPE_B05("B05", "邻居"),
    /**
     * 投资伙伴
     */
    RELA_SUB_TYPE_B06("B06", "投资伙伴"),
    /**
     * 重要关系人
     */
    RELA_SUB_TYPE_B07("B07", "重要关系人"),
    /**
     * 其它社会关系
     */
    RELA_SUB_TYPE_B99("B99", "其它社会关系"),
    /**
     * 自然人股东（控股）
     */
    RELA_SUB_TYPE_C01("C01", "自然人股东（控股）"),
    /**
     * 自然人股东（参股）
     */
    RELA_SUB_TYPE_C02("C02", "自然人股东（参股）"),
    /**
     * 法人股东（控股母公司）
     */
    RELA_SUB_TYPE_C11("C11", "法人股东（控股母公司）"),
    /**
     * 法人股东（参股）
     */
    RELA_SUB_TYPE_C12("C12", "法人股东（参股）"),
    /**
     * 子公司
     */
    RELA_SUB_TYPE_C13("C13", "子公司"),
    /**
     * 投资关系（参股）
     */
    RELA_SUB_TYPE_C14("C14", "投资关系（参股）"),
    /**
     * 总公司
     */
    RELA_SUB_TYPE_C15("C15", "总公司"),
    /**
     * 分公司
     */
    RELA_SUB_TYPE_C16("C16", "分公司"),
    /**
     * 投资伙伴（共同投资人）
     */
    RELA_SUB_TYPE_C17("C17", "投资伙伴（共同投资人）"),
    /**
     * 实际控制人
     */
    RELA_SUB_TYPE_D01("D01", "实际控制人"),
    /**
     * 法定代表人
     */
    RELA_SUB_TYPE_D02("D02", "法定代表人"),
    /**
     * 董事长
     */
    RELA_SUB_TYPE_D03("D03", "董事长"),
    /**
     * 单位负责人
     */
    RELA_SUB_TYPE_D04("D04", "单位负责人"),
    /**
     * 财务负责人
     */
    RELA_SUB_TYPE_D05("D05", "财务负责人"),
    /**
     * 技术负责人
     */
    RELA_SUB_TYPE_D06("D06", "技术负责人"),
    /**
     * 高级管理人
     */
    RELA_SUB_TYPE_37("D98", "高级管理人"),
    /**
     * 其它
     */
    RELA_SUB_TYPE_D99("D99", "其它"),
    /**
     * 重要供货商
     */
    RELA_SUB_TYPE_E01("E01", "重要供货商"),
    /**
     * 重要销货商
     */
    RELA_SUB_TYPE_E02("E02", "重要销货商"),
    /**
     * 竞争对手
     */
    RELA_SUB_TYPE_E11("E11", "竞争对手"),
    /**
     * 提供担保（保证）
     */
    RELA_SUB_TYPE_F10("F10", "提供担保（保证）"),
    /**
     * 被担保（保证）
     */
    RELA_SUB_TYPE_F20("F20", "被担保（保证）"),
    /**
     * 员工
     */
    RELA_SUB_TYPE_G01("G01", "员工"),
    /**
     * 工作单位
     */
    RELA_SUB_TYPE_G02("G02", "工作单位"),
    /**
     * 股东-自然人股东
     */
    RELA_SUB_TYPE_I1("I1", "股东-自然人股东"),
    /**
     * 股东-法人股东
     */
    RELA_SUB_TYPE_I2("I2", "股东-法人股东"),
    /**
     * 股东-其它
     */
    RELA_SUB_TYPE_I99("I99", "股东-其它"),
    /**
     * 高管-实际控制人
     */
    RELA_SUB_TYPE_J1("J1", "高管-实际控制人"),
    /**
     * 高管-董事长
     */
    RELA_SUB_TYPE_J2("J2", "高管-董事长"),
    /**
     * 高管-法定代表人
     */
    RELA_SUB_TYPE_J3("J3", "高管-法定代表人"),
    /**
     * 高管-单位负责人
     */
    RELA_SUB_TYPE_J4("J4", "高管-单位负责人"),
    /**
     * 高管-财务负责人
     */
    RELA_SUB_TYPE_J5("J5", "高管-财务负责人"),
    /**
     * 高管-技术负责人
     */
    RELA_SUB_TYPE_J6("J6", "高管-技术负责人"),
    /**
     * 高管-高级管理人
     */
    RELA_SUB_TYPE_J7("J7", "高管-高级管理人"),
    /**
     * 高管-重要股东
     */
    RELA_SUB_TYPE_J8("J8", "高管-重要股东"),
    /**
     * 高管-其它
     */
    RELA_SUB_TYPE_J99("J99", "高管-其它"),
    ;

    /**
     * 股东
     */
    private final static String I = "I";

    /**
     * 高管
     */
    private final static String J = "J";

    private final String relaSubType;

    private final String relaSubTypeCn;

    RelaSubTypeEnum(String relaSubType, String relaSubTypeCn) {
        this.relaSubType = relaSubType;
        this.relaSubTypeCn = relaSubTypeCn;
    }

    public static RelaSubTypeEnum getRelaSubType(String relaSubType) {
        return Stream.of(RelaSubTypeEnum.values())
                .filter(relaSubTypeEnum -> StrUtil.equals(relaSubTypeEnum.relaSubType, relaSubType))
                .findAny().orElse(null);
    }

    public static String getRelaValueCn(String relaSubType) {
        RelaSubTypeEnum relaSubTypeEnum = getRelaSubType(relaSubType);
        return Objects.isNull(relaSubTypeEnum) ? null : relaSubTypeEnum.relaSubTypeCn;
    }

    /**
     * 是否股东关联类型
     *
     * @param relaType 关联类型
     * @return 返回
     */
    public static boolean isShareholder(String relaType) {
        return StrUtil.equalsIgnoreCase(relaType, I);
    }

    /**
     * 是否高管关联类型
     *
     * @param relaType 关联类型
     * @return 返回
     */
    public static boolean isSeniorManager(String relaType) {
        return StrUtil.equalsIgnoreCase(relaType, J);
    }

    public String getRelaSubType() {
        return relaSubType;
    }

    public String getRelaSubTypeCn() {
        return relaSubTypeCn;
    }
}
