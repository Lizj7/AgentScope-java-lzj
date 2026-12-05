package com.hzbank.risk.newsagent.util;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.aggregations.TopHitsAggregate;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.hzbank.risk.newsagent.constant.CommonConstant;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class HitUtils {

    /**
     * 判断 SearchResponse 内容为空
     *
     * @param searchResponse searchResponse
     * @return 返回
     */
    public static boolean isNull(SearchResponse<?> searchResponse) {
        return Objects.isNull(searchResponse) || Objects.isNull(searchResponse.hits())
                || CollUtil.isEmpty(searchResponse.hits().hits());
    }

    /**
     * 判断 SearchResponse 内容不为空
     *
     * @param searchResponse searchResponse
     * @return 返回
     */
    public static boolean nonNull(SearchResponse<?> searchResponse) {
        return Objects.nonNull(searchResponse) && Objects.nonNull(searchResponse.hits())
                && CollUtil.isNotEmpty(searchResponse.hits().hits());
    }

    /**
     * 返回 SearchResponse 查询内容
     *
     * @param searchResponse searchResponse
     * @return 返回
     */
    public static <T> List<T> getSource(SearchResponse<T> searchResponse) {
        return searchResponse.hits().hits().stream().map(Hit::source).filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 判断 SearchResponse 内容长度等于一
     *
     * @param searchResponse searchResponse
     * @return 返回
     */
    public static boolean lengthEqualsOne(SearchResponse<?> searchResponse) {
        return nonNull(searchResponse) && searchResponse.hits().hits().size() == 1;
    }

    /**
     * 判断 TopHitsAggregate 内容为空
     *
     * @param topHitsAggregate topHitsAggregate
     * @return 返回
     */
    public static boolean isNull(TopHitsAggregate topHitsAggregate) {
        return Objects.isNull(topHitsAggregate) || Objects.isNull(topHitsAggregate.hits())
                || ArrayUtil.isEmpty(topHitsAggregate.hits().hits());
    }

    /**
     * 判断 TopHitsAggregate 内容不为空
     *
     * @param topHitsAggregate topHitsAggregate
     * @return 返回
     */
    public static boolean nonNull(TopHitsAggregate topHitsAggregate) {
        return Objects.nonNull(topHitsAggregate) && Objects.nonNull(topHitsAggregate.hits())
                && ArrayUtil.isNotEmpty(topHitsAggregate.hits().hits());
    }

    /**
     * 判断 TopHitsAggregate 内容长度等于一
     *
     * @param topHitsAggregate topHitsAggregate
     * @return 返回
     */
    public static boolean lengthEqualsOne(TopHitsAggregate topHitsAggregate) {
        return nonNull(topHitsAggregate) && topHitsAggregate.hits().hits().size() == 1;
    }

    /**
     * 把 source 变成 Map
     * 针对 TopHitsAggregate 返回值增加兼容性代码
     *
     * @param source elastic 一条查询结果对象
     * @return 返回
     */
    public static Map<String, Object> getSourceAsMap(Object source) {
        if (Objects.isNull(source)) {
            return MapUtil.newHashMap();
        }
        if (source instanceof JsonData) {
            Map<?, ?> map = ((JsonData) source).to(Map.class);
            return map.entrySet().stream().collect(
                    Collectors.toMap(entry -> entry.getKey().toString(), Map.Entry::getValue)
            );
        }
        return BeanUtil.beanToMap(source, Boolean.FALSE, Boolean.TRUE);
    }

    /**
     * 把 Hit 变成 Map
     *
     * @param hit elastic 一条查询结果对象
     * @return 返回
     */
    public static Map<String, Object> getSourceAsMap(Hit<?> hit) {
        return getSourceAsMap(hit.source());
    }

    /**
     * 把 Hit 变成 Map ,并且获取 id
     *
     * @param hit elastic 一条查询结果对象
     * @return 返回
     */
    public static Map<String, Object> getSourceAsMapWithId(Hit<?> hit) {
        Map<String, Object> map = getSourceAsMap(hit);
        map.put(CommonConstant.ID, hit.id());
        return map;
    }

    /**
     * 把 Hit 变成 Map ,并且获取 searchAfter
     *
     * @param hit elastic 一条查询结果对象
     * @return 返回
     */
    public static Map<String, Object> getSourceAsMapWithSearchAfter(Hit<?> hit) {
        Map<String, Object> map = getSourceAsMap(hit);
        map.put(CommonConstant.SEARCH_AFTER, hit.sort().stream().map(FieldValue::_get).toArray());
        return map;
    }

    /**
     * 把 Hit 变成 Map ,并且获取 id 和 searchAfter
     *
     * @param hit elastic 一条查询结果对象
     * @return 返回
     */
    public static Map<String, Object> getSourceAsMapWithIdAndSearchAfter(Hit<?> hit) {
        Map<String, Object> map = getSourceAsMapWithSearchAfter(hit);
        map.put(CommonConstant.ID, hit.id());
        return map;
    }

    /**
     * 分页查询时获取当前页最后一条记录的 searchAfter
     *
     * @param searchResponse searchResponse
     * @return 返回
     */
    public static <T> Object[] getLastSearchAfter(SearchResponse<T> searchResponse) {
        List<Hit<T>> hits = searchResponse.hits().hits();
        return hits.get(hits.size() - 1).sort().stream().map(FieldValue::_get).toArray();
    }

}
