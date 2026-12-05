package com.hzbank.risk.newsagent.handler.design;

import cn.hutool.core.util.StrUtil;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ID 查询
 *
 * @author yf014
 */
@Component
public class IdsQuery implements BaseQueryHandler {

    @Override
    public String getDsl() {
        return "ids";
    }

    @Override
    public Query query(QueryFilterDTO queryFilterDto) {
        List<String> values = StrUtil.split(JsonData.of(queryFilterDto.getData1()).toString(), CommonConstant.COMMA);
        return Query.of(query -> query.ids(ids -> ids.values(values)));
    }

}
