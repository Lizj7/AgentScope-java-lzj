package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.common.base.CaseFormat;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.ConditionDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.common.SearchDTO;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public enum QueryWrapperUtils {

    // 初始化
    INSTANCE;

    /**
     * 以数字结尾的正则模板
     */
    private static final Pattern END_OF_NUMBER_PATTERN = Pattern.compile("\\d+$");

    /**
     * 组装前段传入的查询条件，mybatis的xml使用，处理 in 和 notIn
     */
    private final static List<String> IN_OR_NOTIN = CollUtil.newArrayList("in", "notIn");

    /**
     * 组装查询条件，业务层使用
     *
     * @param params 查询条件
     * @return 返回
     */
    public static <T> QueryWrapper<T> servicePageSearch(Map<String, Object> params) {
        List<ConditionDTO> conditionDtos = null;
        if (MapUtil.isNotEmpty(params)) {
            conditionDtos = convert(params);
        }
        return parseWhereSql(conditionDtos);
    }

    /**
     * 组装前段传入的查询条件和分页信息，mybatis的xml使用
     *
     * @param pageSearchDto 查询条件
     */
    public static <T> SearchDTO<T> xmlPageSearch(PageSearchDTO pageSearchDto) {
        Page<T> page = new Page<>(pageSearchDto.getCurrent(), pageSearchDto.getSize());
        Map<String, Object> params = MapUtil.newHashMap();
        if (MapUtil.isNotEmpty(pageSearchDto.getParams())) {
            int index;
            Object value;
            Matcher matcher;
            for (Map.Entry<String, Object> entry : pageSearchDto.getParams().entrySet()) {
                if (Objects.nonNull(entry.getValue()) && StrUtil.isBlank(entry.getValue().toString())) {
                    continue;
                }
                index = entry.getKey().indexOf(CommonConstant.VERTICAL);
                if (index > 0 && IN_OR_NOTIN.contains(entry.getKey().substring(0, index))) {
                    value = CollUtil.newArrayList(entry.getValue().toString().split(CommonConstant.COMMA));
                } else {
                    value = entry.getValue();
                }
                if (index > 0) {
                    params.put(entry.getKey().substring(index + 1), value);
                } else {
                    params.put(entry.getKey(), value);
                }
            }
        }
        return new SearchDTO<>(page, params);
    }

    /**
     * 组装前段传入的分页信息，业务层使用
     *
     * @param pageSearchDto 查询条件
     * @return 返回
     */
    public static <T> SearchDTO<T> servicePageSearch(PageSearchDTO pageSearchDto) {
        Page<T> page = new Page<>(pageSearchDto.getCurrent(), pageSearchDto.getSize());
        List<ConditionDTO> conditionDtos = null;
        if (MapUtil.isNotEmpty(pageSearchDto.getParams())) {
            conditionDtos = convert(pageSearchDto.getParams());
        }
        QueryWrapper<T> qw = parseWhereSql(conditionDtos);
        parseOrderSql(qw, pageSearchDto.getColumn(), pageSearchDto.getOrder());
        return new SearchDTO<>(page, qw);
    }

    /**
     * 解析前段传入的条件
     *
     * @param params 查询条件
     * @return 返回
     */
    public static List<ConditionDTO> convert(Map<String, Object> params) {
        List<ConditionDTO> conditionDtos = new ArrayList<>();
        String[] typeColumn;
        ConditionDTO conditionDto;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (Objects.nonNull(entry.getValue()) && StrUtil.isBlank(entry.getValue().toString())) {
                continue;
            }
            typeColumn = StrUtil.splitToArray(entry.getKey(), CommonConstant.VERTICAL);
            if (typeColumn.length != 2) {
                throw new CustomException(SystemErrorCodeEnum.QUERY_WRAPPER, entry.getKey());
            }
            conditionDto = new ConditionDTO(typeColumn[0], typeColumn[1], entry.getValue());
            conditionDtos.add(conditionDto);
        }
        return conditionDtos;
    }

    /**
     * 组装where查询条件
     *
     * @param conditionDtos 查询条件允许为空
     * @return 返回
     */
    private static <T> QueryWrapper<T> parseWhereSql(List<ConditionDTO> conditionDtos) {
        QueryWrapper<T> qw = new QueryWrapper<>();
        if (CollUtil.isNotEmpty(conditionDtos)) {
            String column;
            for (ConditionDTO condition : conditionDtos) {
                column = condition.getColumn();
                column = StrUtil.lowerFirst(column);
                column = endOfNumber(column);
                column = CaseFormat.LOWER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, column);
                switch (condition.getType()) {
                    case "ge":
                        qw.ge(column, condition.getValue());
                        break;
                    case "eq":
                        qw.eq(column, condition.getValue());
                        break;
                    case "gt":
                        qw.gt(column, condition.getValue());
                        break;
                    case "in":
                        qw.in(column, CollUtil.newArrayList(StrUtil.split(condition.getValue().toString(), CommonConstant.COMMA)));
                        break;
                    case "isNotNull":
                        qw.isNotNull(column);
                        break;
                    case "isNull":
                        qw.isNull(column);
                        break;
                    case "le":
                        qw.le(column, condition.getValue());
                        break;
                    case "like":
                        qw.like(column, condition.getValue());
                        break;
                    case "likeLeft":
                        qw.likeLeft(column, condition.getValue());
                        break;
                    case "likeRight":
                        qw.likeRight(column, condition.getValue());
                        break;
                    case "lt":
                        qw.lt(column, condition.getValue());
                        break;
                    case "ne":
                        qw.ne(column, condition.getValue());
                        break;
                    case "notIn":
                        qw.notIn(column, CollUtil.newArrayList(StrUtil.split(condition.getValue().toString(), CommonConstant.COMMA)));
                        break;
                    case "notLike":
                        qw.notLike(column, condition.getValue());
                        break;
                    default:
                        break;
                }
            }
        } else {
            qw.isEmptyOfWhere();
        }
        return qw;
    }

    /**
     * 组装order排序
     *
     * @param queryWrapper 查询条件
     * @param column       字段
     * @param order        排序
     */
    private static void parseOrderSql(QueryWrapper<?> queryWrapper, String column, String order) {
        if (StrUtil.isBlank(column) || StrUtil.isBlank(order)) {
            return;
        }
        List<String> columns = StrUtil.split(column, CommonConstant.COMMA);
        List<String> orders = StrUtil.split(order.toLowerCase(), CommonConstant.COMMA);
        if (columns.size() != orders.size()) {
            return;
        }
        String field;
        for (int i = 0; i < columns.size(); i++) {
            field = StrUtil.lowerFirst(columns.get(i));
            field = endOfNumber(field);
            field = CaseFormat.LOWER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, field);
            switch (orders.get(i)) {
                case "asc":
                case "ascending":
                    queryWrapper.orderByAsc(field);
                    break;
                case "desc":
                case "descending":
                    queryWrapper.orderByDesc(field);
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * 以数字结尾的字段替换加下划线
     *
     * @param str 字符串
     * @return 返回
     */
    public static String endOfNumber(String str) {
        Matcher matcher = END_OF_NUMBER_PATTERN.matcher(str);
        if (matcher.find()) {
            str = str.replace(matcher.group(), CommonConstant.UNDERSCODE + matcher.group());
        }
        return str;
    }
}
