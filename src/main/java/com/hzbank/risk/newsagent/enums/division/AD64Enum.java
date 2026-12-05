package com.hzbank.risk.newsagent.enums.division;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 行政区划 - 宁夏回族自治区
 *
 * @Author liumin
 */
public enum AD64Enum {

    /**
     * 行政区划 - 宁夏回族自治区
     */
    AD_640000("640000", "宁夏回族自治区", null),
    AD_640100("640100", "银川市", "640000"),
    AD_640101("640101", "市辖区", "640100"),
    AD_640104("640104", "兴庆区", "640100"),
    AD_640105("640105", "西夏区", "640100"),
    AD_640106("640106", "金凤区", "640100"),
    AD_640121("640121", "永宁县", "640100"),
    AD_640122("640122", "贺兰县", "640100"),
    AD_640181("640181", "灵武市", "640100"),
    AD_640200("640200", "石嘴山市", "640000"),
    AD_640201("640201", "市辖区", "640200"),
    AD_640202("640202", "大武口区", "640200"),
    AD_640205("640205", "惠农区", "640200"),
    AD_640221("640221", "平罗县", "640200"),
    AD_640300("640300", "吴忠市", "640000"),
    AD_640301("640301", "市辖区", "640300"),
    AD_640302("640302", "利通区", "640300"),
    AD_640303("640303", "红寺堡区", "640300"),
    AD_640323("640323", "盐池县", "640300"),
    AD_640324("640324", "同心县", "640300"),
    AD_640381("640381", "青铜峡市", "640300"),
    AD_640400("640400", "固原市", "640000"),
    AD_640401("640401", "市辖区", "640400"),
    AD_640402("640402", "原州区", "640400"),
    AD_640422("640422", "西吉县", "640400"),
    AD_640423("640423", "隆德县", "640400"),
    AD_640424("640424", "泾源县", "640400"),
    AD_640425("640425", "彭阳县", "640400"),
    AD_640500("640500", "中卫市", "640000"),
    AD_640501("640501", "市辖区", "640500"),
    AD_640502("640502", "沙坡头区", "640500"),
    AD_640521("640521", "中宁县", "640500"),
    AD_640522("640522", "海原县", "640500"),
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

    AD64Enum(String sortNo, String sortName, String fatherSort) {
        this.sortNo = sortNo;
        this.sortName = sortName;
        this.fatherSort = fatherSort;
    }

    public static SelectDTO getBySortNo(String sortNo) {
        AD64Enum ad64Enum = Stream.of(AD64Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad64Enum)) {
            return null;
        }
        SelectDTO selectDTO = new SelectDTO();
        selectDTO.setSortNo(sortNo);
        selectDTO.setSortName(ad64Enum.sortName);
        selectDTO.setFatherSort(ad64Enum.fatherSort);
        return selectDTO;
    }

    public static String getSortName(String sortNo) {
        AD64Enum ad64Enum = Stream.of(AD64Enum.values())
                .filter(administrativeDivisionEnum -> StrUtil.equals(administrativeDivisionEnum.sortNo, sortNo))
                .findAny().orElse(null);
        if (Objects.isNull(ad64Enum)) {
            return null;
        }
        return ad64Enum.sortName;
    }
}
