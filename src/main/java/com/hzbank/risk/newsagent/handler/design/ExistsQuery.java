package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 存在查询
 *
 * @author yf014
 */
@Component
public class ExistsQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "exists";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.exists(
                        exists -> exists.field(queryFilterDto.getItemNo())
                )
        );
    }

}
