package com.hzbank.risk.newsagent.handler.design;

import cn.hutool.core.collection.CollUtil;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermsQueryField;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * NOT IN 查询
 *
 * @author yf014
 */
@Component
public class NotTermsQuery implements BaseQueryHandler {

    private final static Integer SIZE = 512;

    private final static Integer SCALE = 0;

    @Override
    public String getDsl() {
        return "notTerms";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        List<FieldValue> values = split(queryFilterDto.getData1());
        if (CollUtil.isEmpty(values)) {
            return null;
        }
        int page = BigDecimal.valueOf(values.size()).divide(BigDecimal.valueOf(SIZE), SCALE, RoundingMode.UP).intValue();
        BoolQuery.Builder boolQueryBuilder = new BoolQuery.Builder();
        List<FieldValue> subValues;
        for (int i = 0; i < page; i++) {
            if (i == page - 1) {
                subValues = values.subList(i * SIZE, values.size());
            } else {
                subValues = values.subList(i * SIZE, (i + 1) * SIZE);
            }
            boolQueryBuilder.mustNot(
                    new Query.Builder().terms(
                            new co.elastic.clients.elasticsearch._types.query_dsl.TermsQuery.Builder()
                                    .field(queryFilterDto.getItemNo()).terms(
                                            new TermsQueryField.Builder().value(subValues).build()
                                    ).build()
                    ).build()
            );
        }
        if (Objects.nonNull(queryFilterDto.getBoost())) {
            boolQueryBuilder.boost(queryFilterDto.getBoost());
        }
        return Query.of(query -> query.bool(boolQueryBuilder.build()));
    }

}
