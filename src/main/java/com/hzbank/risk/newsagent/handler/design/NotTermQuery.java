package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import com.hzbank.risk.newsagent.factory.QueryFactory;
import org.springframework.stereotype.Component;

/**
 * 不等于查询
 *
 * @author yf014
 */
@Component
public class NotTermQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "notTerm";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.bool(
                        bool -> bool.mustNot(QueryFactory.getQueryHandler("term").query(queryFilterDto))
                )
        );
    }

}
