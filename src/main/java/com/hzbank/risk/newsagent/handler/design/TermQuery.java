package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 等于查询
 *
 * @author yf014
 */
@Component
public class TermQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "term";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.term(
                        term -> term.field(queryFilterDto.getItemNo())
                                .value(FieldValue.of(JsonData.of(queryFilterDto.getData1())))
                )
        );
    }

}
