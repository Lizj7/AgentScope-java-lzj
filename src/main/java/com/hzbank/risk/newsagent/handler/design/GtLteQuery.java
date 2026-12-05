package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 大于并且小于等于查询
 *
 * @author yf014
 */
@Component
public class GtLteQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "gtLte";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.range(
                        range -> range.field(queryFilterDto.getItemNo()).gt(JsonData.of(queryFilterDto.getData1()))
                                .lte(JsonData.of(queryFilterDto.getData2()))
                )
        );
    }

}
