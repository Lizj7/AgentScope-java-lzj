package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 全文检索
 *
 * @author yf014
 */
@Component
public class MatchQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "match";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.match(
                        match -> match.field(queryFilterDto.getItemNo()).operator(Operator.Or).maxExpansions(50)
                                .query(FieldValue.of(JsonData.of(queryFilterDto.getData1())))
                )
        );
    }

}
