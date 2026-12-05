package com.hzbank.risk.newsagent.enums.cust;

import cn.hutool.core.util.StrUtil;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * 性别
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public enum GenderEnum {

    /**
     * 女
     */
    GENDER_0("0", "女"),
    /**
     * 男
     */
    GENDER_1("1", "男"),
    /**
     * 未知的性别
     */
    GENDER_3("3", "未知的性别"),
    /**
     * 未说明的性别
     */
    GENDER_9("9", "未说明的性别");

    private final String gender;

    private final String genderCn;

    GenderEnum(String gender, String genderCn) {
        this.gender = gender;
        this.genderCn = genderCn;
    }

    public static GenderEnum getByGender(String gender) {
        return Stream.of(GenderEnum.values()).filter(genderEnum -> StrUtil.equals(genderEnum.gender, gender)).findAny()
                .orElse(null);
    }

    public static String getGenderCn(String gender) {
        GenderEnum genderEnum = getByGender(gender);
        return Objects.isNull(genderEnum) ? null : genderEnum.genderCn;
    }

    public String getGender() {
        return gender;
    }

    public String getGenderCn() {
        return genderCn;
    }
}
