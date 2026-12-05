package com.hzbank.risk.newsagent.handler.design;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author yf014
 */
public interface BaseQueryHandler {

    String getDsl();

    /**
     * 使查询条件转换成ES查询对象
     *
     * @param queryFilterDto 查询条件
     * @return 返回
     */
    Query query(QueryFilterDTO queryFilterDto);

    /**
     * 对于多值的数据进行分割，返回集合
     *
     * @param data1 数据
     * @return 返回
     */
    default List<FieldValue> split(Object data1) {
        if (Objects.isNull(data1)) {
            return CollUtil.newArrayList();
        }
        return Stream.of(data1.toString().split(CommonConstant.WHITE_SPACE_CHARACTER_OR_COMMA))
                .map(String::trim).filter(StrUtil::isNotBlank).distinct().map(JsonData::of).map(FieldValue::of)
                .collect(Collectors.toList());
    }

}
