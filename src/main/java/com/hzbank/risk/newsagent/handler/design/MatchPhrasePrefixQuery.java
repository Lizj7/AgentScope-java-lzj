package com.hzbank.risk.newsagent.handler.design;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

/**
 * 短语前缀查询，字段类型text限定
 *
 * @author yf014
 */
@Component
public class MatchPhrasePrefixQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "matchPhrasePrefix";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        return Query.of(
                query -> query.matchPhrasePrefix(
                        matchPhrasePrefix -> matchPhrasePrefix.field(queryFilterDto.getItemNo()).slop(0)
                                .query(JsonData.of(queryFilterDto.getData1()).toString()).maxExpansions(50)
                )
        );
    }

}
