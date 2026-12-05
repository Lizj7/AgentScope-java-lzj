package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 上海市
 *
 * @Author liumin
 */
public enum AD31Enum {

    /**
     * 行政区划 - 上海市
     */
    AD_310000("310000", "上海市", null),
    AD_310100("310100", "市辖区", "310000"),
    AD_310101("310101", "黄浦区", "310100"),
    AD_310104("310104", "徐汇区", "310100"),
    AD_310105("310105", "长宁区", "310100"),
    AD_310106("310106", "静安区", "310100"),
    AD_310107("310107", "普陀区", "310100"),
    AD_310109("310109", "虹口区", "310100"),
    AD_310110("310110", "杨浦区", "310100"),
    AD_310112("310112", "闵行区", "310100"),
    AD_310113("310113", "宝山区", "310100"),
    AD_310114("310114", "嘉定区", "310100"),
    AD_310115("310115", "浦东新区", "310100"),
    AD_310116("310116", "金山区", "310100"),
    AD_310117("310117", "松江区", "310100"),
    AD_310118("310118", "青浦区", "310100"),
    AD_310120("310120", "奉贤区", "310100"),
    AD_310151("310151", "崇明区", "310100"),
    AD_310200("310200", "县", "310000"),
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

    AD31Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD31Enum ad31Enum = Stream.of(AD31Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad31Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad31Enum.sortName);
        selectDTO.setFatherSort(ad31Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD31Enum ad31Enum = Stream.of(AD31Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad31Enum)) {
            return null;
        }
        return ad31Enum.sortName;
    }
}
