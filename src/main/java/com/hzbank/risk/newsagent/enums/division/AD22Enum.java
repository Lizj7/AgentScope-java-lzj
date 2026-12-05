package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 吉林省
 *
 * @Author liumin
 */
public enum AD22Enum {

    /**
     * 行政区划 - 吉林省
     */
    AD_220000("220000", "吉林省", null),
    AD_220100("220100", "长春市", "220000"),
    AD_220101("220101", "市辖区", "220100"),
    AD_220102("220102", "南关区", "220100"),
    AD_220103("220103", "宽城区", "220100"),
    AD_220104("220104", "朝阳区", "220100"),
    AD_220105("220105", "二道区", "220100"),
    AD_220106("220106", "绿园区", "220100"),
    AD_220112("220112", "双阳区", "220100"),
    AD_220113("220113", "九台区", "220100"),
    AD_220122("220122", "农安县", "220100"),
    AD_220182("220182", "榆树市", "220100"),
    AD_220183("220183", "德惠市", "220100"),
    AD_220200("220200", "吉林市", "220000"),
    AD_220201("220201", "市辖区", "220200"),
    AD_220202("220202", "昌邑区", "220200"),
    AD_220203("220203", "龙潭区", "220200"),
    AD_220204("220204", "船营区", "220200"),
    AD_220211("220211", "丰满区", "220200"),
    AD_220221("220221", "永吉县", "220200"),
    AD_220281("220281", "蛟河市", "220200"),
    AD_220282("220282", "桦甸市", "220200"),
    AD_220283("220283", "舒兰市", "220200"),
    AD_220284("220284", "磐石市", "220200"),
    AD_220300("220300", "四平市", "220000"),
    AD_220301("220301", "市辖区", "220300"),
    AD_220302("220302", "铁西区", "220300"),
    AD_220303("220303", "铁东区", "220300"),
    AD_220322("220322", "梨树县", "220300"),
    AD_220323("220323", "伊通满族自治县", "220300"),
    AD_220381("220381", "公主岭市", "220300"),
    AD_220382("220382", "双辽市", "220300"),
    AD_220400("220400", "辽源市", "220000"),
    AD_220401("220401", "市辖区", "220400"),
    AD_220402("220402", "龙山区", "220400"),
    AD_220403("220403", "西安区", "220400"),
    AD_220421("220421", "东丰县", "220400"),
    AD_220422("220422", "东辽县", "220400"),
    AD_220500("220500", "通化市", "220000"),
    AD_220501("220501", "市辖区", "220500"),
    AD_220502("220502", "东昌区", "220500"),
    AD_220503("220503", "二道江区", "220500"),
    AD_220521("220521", "通化县", "220500"),
    AD_220523("220523", "辉南县", "220500"),
    AD_220524("220524", "柳河县", "220500"),
    AD_220581("220581", "梅河口市", "220500"),
    AD_220582("220582", "集安市", "220500"),
    AD_220600("220600", "白山市", "220000"),
    AD_220601("220601", "市辖区", "220600"),
    AD_220602("220602", "浑江区", "220600"),
    AD_220605("220605", "江源区", "220600"),
    AD_220621("220621", "抚松县", "220600"),
    AD_220622("220622", "靖宇县", "220600"),
    AD_220623("220623", "长白朝鲜族自治县", "220600"),
    AD_220681("220681", "临江市", "220600"),
    AD_220700("220700", "松原市", "220000"),
    AD_220701("220701", "市辖区", "220700"),
    AD_220702("220702", "宁江区", "220700"),
    AD_220721("220721", "前郭尔罗斯蒙古族自治县", "220700"),
    AD_220722("220722", "长岭县", "220700"),
    AD_220723("220723", "乾安县", "220700"),
    AD_220781("220781", "扶余市", "220700"),
    AD_220800("220800", "白城市", "220000"),
    AD_220801("220801", "市辖区", "220800"),
    AD_220802("220802", "洮北区", "220800"),
    AD_220821("220821", "镇赉县", "220800"),
    AD_220822("220822", "通榆县", "220800"),
    AD_220881("220881", "洮南市", "220800"),
    AD_220882("220882", "大安市", "220800"),
    AD_222400("222400", "延边朝鲜族自治州", "220000"),
    AD_222401("222401", "延吉市", "222400"),
    AD_222402("222402", "图们市", "222400"),
    AD_222403("222403", "敦化市", "222400"),
    AD_222404("222404", "珲春市", "222400"),
    AD_222405("222405", "龙井市", "222400"),
    AD_222406("222406", "和龙市", "222400"),
    AD_222424("222424", "汪清县", "222400"),
    AD_222426("222426", "安图县", "222400"),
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

    AD22Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD22Enum ad22Enum = Stream.of(AD22Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad22Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad22Enum.sortName);
        selectDTO.setFatherSort(ad22Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD22Enum ad22Enum = Stream.of(AD22Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad22Enum)) {
            return null;
        }
        return ad22Enum.sortName;
    }
}
