package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 前缀模糊查询
 *
 * @author yf014
 */
@Component
public class PrefixQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "prefix";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.prefix(
                        prefix -> prefix.field(queryFilterDto.getItemNo())
                                .value(JsonData.of(queryFilterDto.getData1()).toString())
                )
        );
    }

}
