package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 证件类型
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum CertTypeEnum {

    /**
     *
     */
    CERT_TYPE_1("1", ""),
    /**
     * 企业法人营业执照
     */
    CERT_TYPE_2("2", "企业法人营业执照"),
    /**
     * 企业营业执照
     */
    CERT_TYPE_3("3", "企业营业执照"),
    /**
     * 政府人事机构部门或编制委员会的批文
     */
    CERT_TYPE_4("4", "政府人事机构部门或编制委员会的批文"),
    /**
     * 事业单位法人登记证书
     */
    CERT_TYPE_5("5", "事业单位法人登记证书"),
    /**
     *
     */
    CERT_TYPE_6("6", ""),
    /**
     * 社会团体登记证书
     */
    CERT_TYPE_7("7", "社会团体登记证书"),
    /**
     * 上级主管部门批文或证明
     */
    CERT_TYPE_8("8", "上级主管部门批文或证明"),
    /**
     * 工会法人资格证书
     */
    CERT_TYPE_9("9", "工会法人资格证书"),
    /**
     * 身份证
     */
    CERT_TYPE_00("00", "身份证"),
    /**
     * 外国护照
     */
    CERT_TYPE_01("01", "外国护照"),
    /**
     * 军人证
     */
    CERT_TYPE_02("02", "军人证"),
    /**
     * 回乡证
     */
    CERT_TYPE_03("03", "回乡证"),
    /**
     * 户口簿
     */
    CERT_TYPE_04("04", "户口簿"),
    /**
     * 武装警察证
     */
    CERT_TYPE_05("05", "武装警察证"),
    /**
     * 港澳通行证
     */
    CERT_TYPE_06("06", "港澳通行证"),
    /**
     * 台湾通行证
     */
    CERT_TYPE_07("07", "台湾通行证"),
    /**
     * 中国护照
     */
    CERT_TYPE_08("08", "中国护照"),
    /**
     *
     */
    CERT_TYPE_09("09", ""),
    /**
     * 民办非企业登记证书
     */
    CERT_TYPE_10("10", "民办非企业登记证书"),
    /**
     * 驻华机构登记证
     */
    CERT_TYPE_11("11", "驻华机构登记证"),
    /**
     * 个体工商户营业执照
     */
    CERT_TYPE_12("12", "个体工商户营业执照"),
    /**
     * 企业名称预先核准通知书
     */
    CERT_TYPE_13("13", "企业名称预先核准通知书"),
    /**
     * 组织机构代码证
     */
    CERT_TYPE_14("14", "组织机构代码证"),
    /**
     * 国税税务登记证
     */
    CERT_TYPE_15("15", "国税税务登记证"),
    /**
     * 地税税务登记证
     */
    CERT_TYPE_16("16", "地税税务登记证"),
    /**
     * 批准证书
     */
    CERT_TYPE_17("17", "批准证书"),
    /**
     * 进出口业务资格证书
     */
    CERT_TYPE_18("18", "进出口业务资格证书"),
    /**
     * 外贸易经营者备案登记表
     */
    CERT_TYPE_19("19", "外贸易经营者备案登记表"),
    /**
     * 金融机构许可证
     */
    CERT_TYPE_20("20", "金融机构许可证"),
    /**
     * 外汇业务核准件
     */
    CERT_TYPE_21("21", "外汇业务核准件"),
    /**
     * 外汇登记证
     */
    CERT_TYPE_22("22", "外汇登记证"),
    /**
     * 开户许可证
     */
    CERT_TYPE_23("23", "开户许可证"),
    /**
     * 办学许可证
     */
    CERT_TYPE_24("24", "办学许可证"),
    /**
     * 境外机构证件
     */
    CERT_TYPE_25("25", "境外机构证件"),
    /**
     * 机构信用代码
     */
    CERT_TYPE_26("26", "机构信用代码"),
    /**
     * 贷款卡
     */
    CERT_TYPE_27("27", "贷款卡"),
    /**
     * 房地产开发企业资质证书
     */
    CERT_TYPE_28("28", "房地产开发企业资质证书"),
    /**
     *
     */
    CERT_TYPE_29("29", ""),
    /**
     * 统一社会信用代码
     */
    CERT_TYPE_30("30", "统一社会信用代码"),
    /**
     * 外资投资企业办事机构注册证
     */
    CERT_TYPE_31("31", "外资投资企业办事机构注册证"),
    /**
     * 质量体系认证证书
     */
    CERT_TYPE_32("32", "质量体系认证证书"),
    /**
     * 建筑业企业资质证书
     */
    CERT_TYPE_33("33", "建筑业企业资质证书"),
    /**
     * 外国人永久居留身份证
     */
    CERT_TYPE_80("80", "外国人永久居留身份证"),
    /**
     * 境外永久居留权证
     */
    CERT_TYPE_81("81", "境外永久居留权证"),
    /**
     * 外交官证
     */
    CERT_TYPE_82("82", "外交官证"),
    /**
     * 港澳居住证
     */
    CERT_TYPE_83("83", "港澳居住证"),
    /**
     * 台湾居住证
     */
    CERT_TYPE_84("84", "台湾居住证"),
    /**
     * 特殊机构代码附码
     */
    CERT_TYPE_94("94", "特殊机构代码附码"),
    /**
     * 海关注册码
     */
    CERT_TYPE_95("95", "海关注册码"),
    /**
     * 产品管理人
     */
    CERT_TYPE_96("96", "产品管理人"),
    /**
     * SWIFT码
     */
    CERT_TYPE_97("97", "SWIFT码"),
    /**
     * 特殊国家地区客户证件
     */
    CERT_TYPE_98("98", "特殊国家地区客户证件"),
    /**
     * 其他
     */
    CERT_TYPE_99("99", "其他");

    private final String certType;

    private final String certTypeCn;

    CertTypeEnum(String certType, String certTypeCn) {
        this.certType = certType;
        this.certTypeCn = certTypeCn;
    }

    public static CertTypeEnum getByCertType(String certType) {
        return Stream.of(CertTypeEnum.values())
                .filter(certTypeEnum -> StrUtil.equals(certTypeEnum.certType, certType))
                .findAny().orElse(null);
    }

    public static String getCertTypeCn(String certType) {
        CertTypeEnum certTypeEnum = getByCertType(certType);
        return Objects.isNull(certTypeEnum) ? null : certTypeEnum.certTypeCn;
    }

    public String getCertType() {
        return certType;
    }

    public String getCertTypeCn() {
        return certTypeCn;
    }
}
