package com.hzbank.risk.newsagent.constant;

import java.math.BigDecimal;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CommonConstant {

    /**
     * mybatisplus分页查询后IPage不拷贝到PageDTO的字段
     */
    public static final String RECORDS = "records";

    /**
     * hbase主键
     */
    public static final String ROWKEY = "rowkey";

    /**
     * elastic主键
     */
    public static final String ID = "id";

    /**
     * elastic排序字段
     */
    public static final String SEARCH_AFTER = "searchAfter";

    /**
     * elastic字段最长值为1 << 15 - 2，代码限制1 << 14
     */
    public static final int MAX_BYTES_LENGTH = 1 << 14;

    /**
     * 正则表示中匹配任意多个空白字符，包括空格、制表符（\t）、垂直制表符（\v）、换页符（\f）、换行符（\n）、回车符（\r）或者逗号
     */
    public static final String WHITE_SPACE_CHARACTER_OR_COMMA = "\\s+|,";

    /**
     * 一万
     */
    public static final BigDecimal TEN_THOUSAND = BigDecimal.valueOf(10000);

    /**
     * Windows系统名前缀
     */
    public static final String WINDOWS = "Windows";

    /**
     * Linux系统名前缀
     */
    public static final String LINUX = "Linux";

    /**
     * 东八区8小时的毫秒值
     */
    public static final long EIGHT_HOURS = 8 * 60 * 60 * 1000;

    /**
     * 英语中的“-”
     */
    public static final String HYPHEN = "-";

    /**
     * 英语中的“”
     */
    public static final String EMPTY = "";

    /**
     * 英语中的“ ”
     */
    public static final String SPACE = " ";

    /**
     * 英语中的“.”
     */
    public static final String POINT = ".";

    /**
     * 英语中的“,”
     */
    public static final String COMMA = ",";

    /**
     * 英语中的“*”
     */
    public static final String ASTERISK = "*";

    /**
     * 英语中的“:”
     */
    public static final String COLON = ":";

    /**
     * 英语中的“_”
     */
    public static final String UNDERSCODE = "_";

    /**
     * 英语中的“|”
     */
    public static final String VERTICAL = "|";

    /**
     * 英语中的“'”
     */
    public static final String QUOTE = "'";

    /**
     * 英语中的“"”
     */
    public static final String DOUBLE_QUOTE = "\"";

    /**
     * 英语中的“;”
     */
    public static final String SEMICOLON = ";";

    /**
     * 英语中的“~”
     */
    public static final String TILDE = "~";

    /**
     * 英语中的“\n”
     */
    public static final String LINE_BREAK = "\n";

    /**
     * 英语中的“+”
     */
    public static final String ADDITIVE = "+";

    /**
     * 英语中的“$”
     */
    public static final String DOLLAR = "$";

    /**
     * 前中括号
     */
    public static final String OPENING_BRACKETS = "[";

    /**
     * 后中括号
     */
    public static final String CLOSING_BRACKETS = "]";

    /**
     * 前大括号
     */
    public static final String OPENING_BRACES = "{";

    /**
     * 后大括号
     */
    public static final String CLOSING_BRACES = "}";

    /**
     * 前圆括号
     */
    public static final String OPENING_PARENTHESES = "(";

    /**
     * 后圆括号
     */
    public static final String CLOSING_PARENTHESES = ")";

    /**
     * 正斜杠
     */
    public static final String FORWARD_SLASH = "/";

    /**
     * 反斜杠
     */
    public static final String BACK_SLASH = "\\";

    /**
     * 科学记数法正则表达式
     */
    public static final String SCIENTFIC_NTATION = "^((-?\\d+.?\\d*)[Ee]{1}(-?\\d+))$";

    /**
     * 字符串零
     */
    public static final String CHAR_ZERO = "0";

    /**
     * 字符串一
     */
    public static final String CHAR_ONE = "1";

    /**
     * 字符串二
     */
    public static final String CHAR_TWO = "2";

    /**
     * 字符串三
     */
    public static final String CHAR_THREE = "3";

    /**
     * 字符串四
     */
    public static final String CHAR_FOUR = "4";

    /**
     * 字符串五
     */
    public static final String CHAR_FIVE = "5";

    /**
     * 字符串六
     */
    public static final String CHAR_SIX = "6";

    /**
     * 字符串七
     */
    public static final String CHAR_SEVEN = "7";

    /**
     * 字符串八
     */
    public static final String CHAR_EIGHT = "8";

    /**
     * 字符串九
     */
    public static final String CHAR_NINE = "9";

    /**
     * 字符串十
     */
    public static final String CHAR_TEN = "10";

    /**
     * 数字负一
     */
    public static final int NUMBER_DOWN_ONE = -1;

    /**
     * 数字负二
     */
    public static final int NUMBER_DOWN_TWO = -2;

    /**
     * 数字零
     */
    public static final int NUMBER_ZERO = 0;

    /**
     * 数字一
     */
    public static final int NUMBER_ONE = 1;

    /**
     * 数字二
     */
    public static final int NUMBER_TWO = 2;

    /**
     * 数字三
     */
    public static final int NUMBER_THREE = 3;

    /**
     * 数字四
     */
    public static final int NUMBER_FOUR = 4;

    /**
     * 数字五
     */
    public static final int NUMBER_FIVE = 5;

    /**
     * 数字六
     */
    public static final int NUMBER_SIX = 6;

    /**
     * 数字七
     */
    public static final int NUMBER_SEVEN = 7;

    /**
     * 数字八
     */
    public static final int NUMBER_EIGHT = 8;

    /**
     * 数字九
     */
    public static final int NUMBER_NINE = 9;

    /**
     * 数字十
     */
    public static final int NUMBER_TEN = 10;

    /**
     * 字符串true
     */
    public static final String TRUE = "true";

    /**
     * 字符串false
     */
    public static final String FALSE = "false";

    /**
     * 系统
     */
    public static final String SYSTEM = "system";

    /**
     *
     */
    public static final String SPLIT_LIST = "','";

    /**
     * 中文的分号
     */
    public static final String SEMICOLON_CN = "；";

    /**
     * 中文的逗号
     */
    public static final String COMMA_CN = "，";

    /**
     * 中文 空
     */
    public static final String EMPTY_CN = "空";

}
