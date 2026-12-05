package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 模糊查询
 *
 * @author yf014
 */
@Component
public class WildcardQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "wildcard";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        String value = CommonConstant.ASTERISK.concat(JsonData.of(queryFilterDto.getData1()).toString())
                .concat(CommonConstant.ASTERISK);
        return Query.of(query -> query.wildcard(wildcard -> wildcard.field(queryFilterDto.getItemNo()).value(value)));
    }

}
