package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import co.elastic.clients.elasticsearch.ElasticsearchAsyncClient;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.*;
import co.elastic.clients.elasticsearch._types.mapping.TypeMapping;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.*;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import co.elastic.clients.elasticsearch.indices.*;
import co.elastic.clients.json.JsonData;
import co.elastic.clients.json.JsonpMapper;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import com.alibaba.fastjson2.JSON;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.ElasticQueryDTO;
import com.hzbank.risk.newsagent.dto.common.ElasticSettingsDTO;
import com.hzbank.risk.newsagent.dto.common.QueryFilterDTO;
import com.hzbank.risk.newsagent.enums.CustomErrorCodeEnum;
import com.hzbank.risk.newsagent.factory.QueryFactory;
import jakarta.json.stream.JsonParser;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.*;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author yf014
 */
@Slf4j
@SuppressWarnings({"unused"})
public class ElasticUtils {

    private static ElasticsearchClient elasticsearchClient;

    private static ElasticsearchAsyncClient elasticsearchAsyncClient;

    private static final String ELASTIC_MAPPING_PATH = PropertiesUtils.getProperty("elastic.mapping.path");

    private ElasticUtils() {
    }

    public static void setElasticsearchClient(ElasticsearchClient elasticsearchClient) {
        ElasticUtils.elasticsearchClient = elasticsearchClient;
    }

    public static void setElasticsearchAsyncClient(ElasticsearchAsyncClient elasticsearchAsyncClient) {
        ElasticUtils.elasticsearchAsyncClient = elasticsearchAsyncClient;
    }

    /**
     * 查询索引，如果查询所有传入“*”，如果知道索引前缀，可改为传入“indexPrefix+'*'”，支持多个索引前缀
     *
     * @param indicesPrefix 索引前缀
     * @return 返回
     */
    public static List<String> getIndex(String... indicesPrefix) {
        try {
            GetIndexResponse getIndexResponse = elasticsearchClient.indices()
                    .get(builder -> builder.index(CollUtil.newArrayList(indicesPrefix)));
            Set<String> indices = getIndexResponse.result().keySet();
            if (ArrayUtil.isEmpty(indices)) {
                return CollUtil.newArrayList();
            }
            return CollUtil.newArrayList(indices);
        } catch (Exception e) {
            String s = "indices ".concat(JSON.toJSONString(indicesPrefix)).concat(" getIndex communication failed");
            log.error(s, e);
            return CollUtil.newArrayList();
        }
    }

    /**
     * 新建index，settings，mapping
     *
     * @param index              索引
     * @param mapping            elastic 的 mapping 设置
     * @param elasticSettingsDto elastic 的 settings 设置
     * @return 返回
     */
    public static boolean creatIndex(String index, String mapping, ElasticSettingsDTO elasticSettingsDto) {
        try {
            IndexSettings indexSettings = new IndexSettings
                    .Builder()
                    .otherSettings("index.mapping.total_fields.limit", elasticSettingsDto.getTotalFieldsLimitJd())
                    .otherSettings("index.number_of_shards", elasticSettingsDto.getShardsNumberJd())
                    .otherSettings("index.number_of_replicas", elasticSettingsDto.getReplicasNumberJd())
                    .otherSettings("index.refresh_interval", elasticSettingsDto.getRefreshIntervalJd())
                    .otherSettings("index.translog.durability", JsonData.of("async"))
                    .otherSettings("index.translog.sync_interval", JsonData.of("120s"))
                    .otherSettings("index.translog.flush_threshold_size", JsonData.of("5gb"))
                    .otherSettings("index.search.slowlog.threshold.fetch.debug", JsonData.of("500ms"))
                    .otherSettings("index.search.slowlog.threshold.fetch.info", JsonData.of("800ms"))
                    .otherSettings("index.search.slowlog.threshold.fetch.trace", JsonData.of("200ms"))
                    .otherSettings("index.search.slowlog.threshold.fetch.warn", JsonData.of("1s"))
                    .otherSettings("index.search.slowlog.threshold.query.debug", JsonData.of("2s"))
                    .otherSettings("index.search.slowlog.threshold.query.info", JsonData.of("5s"))
                    .otherSettings("index.search.slowlog.threshold.query.trace", JsonData.of("500ms"))
                    .otherSettings("index.search.slowlog.threshold.query.warn", JsonData.of("10s"))
                    .otherSettings("index.indexing.slowlog.threshold.index.debug", JsonData.of("2s"))
                    .otherSettings("index.indexing.slowlog.threshold.index.info", JsonData.of("5s"))
                    .otherSettings("index.indexing.slowlog.threshold.index.trace", JsonData.of("500ms"))
                    .otherSettings("index.indexing.slowlog.threshold.index.warn", JsonData.of("10s"))
                    .otherSettings("index.merge.policy.segments_per_tier", JsonData.of(24))
                    .otherSettings("index.merge.policy.max_merged_segment", JsonData.of("2gb"))
                    .otherSettings("index.routing.allocation.total_shards_per_node", JsonData.of(-1))
                    .otherSettings("index.unassigned.node_left.delayed_timeout", JsonData.of("7200m"))
                    // ik + pinyin
                    .otherSettings("analysis.analyzer.ik_smart_pinyin.type", JsonData.of("custom"))
                    .otherSettings("analysis.analyzer.ik_smart_pinyin.tokenizer", JsonData.of("ik_smart"))
                    .otherSettings("analysis.analyzer.ik_smart_pinyin.filter", JsonData.of("pinyin"))
                    .otherSettings("analysis.analyzer.ik_max_word_pinyin.type", JsonData.of("custom"))
                    .otherSettings("analysis.analyzer.ik_max_word_pinyin.tokenizer", JsonData.of("ik_max_word"))
                    .otherSettings("analysis.analyzer.ik_max_word_pinyin.filter", JsonData.of("pinyin"))
                    .otherSettings("analysis.filter.pinyin.type", JsonData.of("pinyin"))
                    .otherSettings("analysis.filter.pinyin.keep_first_letter", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_separate_first_letter", JsonData.of(Boolean.FALSE))
                    .otherSettings("analysis.filter.pinyin.limit_first_letter_length", JsonData.of(16))
                    .otherSettings("analysis.filter.pinyin.keep_full_pinyin", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_joined_full_pinyin", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_none_chinese", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_none_chinese_together", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_none_chinese_in_first_letter", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_none_chinese_in_joined_full_pinyin", JsonData.of(Boolean.FALSE))
                    .otherSettings("analysis.filter.pinyin.none_chinese_pinyin_tokenize", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.keep_original", JsonData.of(Boolean.FALSE))
                    .otherSettings("analysis.filter.pinyin.lowercase", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.trim_whitespace", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.remove_duplicated_term", JsonData.of(Boolean.TRUE))
                    .otherSettings("analysis.filter.pinyin.ignore_pinyin_offset", JsonData.of(Boolean.FALSE))
                    .build();
            JsonpMapper jsonpMapper = elasticsearchClient._jsonpMapper();
            JsonParser jsonParser = jsonpMapper.jsonProvider().createParser(new StringReader(mapping));
            TypeMapping typeMapping = TypeMapping._DESERIALIZER.deserialize(jsonParser, jsonpMapper);
            CreateIndexResponse createIndexResponse = elasticsearchClient.indices()
                    .create(builder -> builder.index(index).settings(indexSettings).mappings(typeMapping));
            return createIndexResponse.acknowledged();
        } catch (Exception e) {
            String s = "indices ".concat(index).concat(" creatIndex communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 更新索引的 settings 属性
     *
     * @param settings elastic 的 settings 设置
     * @param indices  索引
     * @return 返回
     */
    public static boolean updateSettings(Map<String, ?> settings, String... indices) {
        try {
            List<String> index = CollUtil.newArrayList(Arrays.stream(indices).collect(Collectors.toSet()));
            IndexSettings indexSettings = IndexSettings.of(
                    builder -> builder.otherSettings(settings.entrySet().stream()
                            .collect(Collectors.toMap(Entry::getKey, entry -> JsonData.of(entry.getValue()))))
            );
            PutIndicesSettingsResponse putIndicesSettingsResponse = elasticsearchClient.indices()
                    .putSettings(builder -> builder.index(index).settings(indexSettings));
            if (putIndicesSettingsResponse.acknowledged()) {
                return Boolean.TRUE;
            } else {
                log.error("indices {} updateSettings communication failed", JSON.toJSONString(indices));
                return Boolean.FALSE;
            }
        } catch (Exception e) {
            String s = "indices ".concat(JSON.toJSONString(indices)).concat(" updateSettings communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 需提前写好 mapping 文件，且文件格式为 json
     * 文件根路径：resources/mapping
     * 获取索引的 mapping 信息
     *
     * @param jsonFileName mapping 的 json 格式文件名称
     * @return 返回
     */
    public static String creatMapping(String jsonFileName) {
        String os = System.getProperty("os.name");
        String mappingPath;
        if (os.startsWith(CommonConstant.WINDOWS)) {
            mappingPath = new Object() {
                String getPath() {
                    return Objects.requireNonNull(this.getClass().getClassLoader().getResource("mapping")).getPath();
                }
            }.getPath();
            mappingPath = new File(mappingPath).getAbsolutePath();
        } else if (os.startsWith(CommonConstant.LINUX)) {
            mappingPath = ELASTIC_MAPPING_PATH;
        } else {
            return null;
        }
        return FileUtil.readString(
                new File(mappingPath.concat(File.separator).concat(jsonFileName).concat(".json")),
                Charset.defaultCharset()
        );
    }

    /**
     * 批量判断指定的索引是否存在
     *
     * @param indices 索引
     * @return 返回
     */
    public static boolean isExistsIndices(String... indices) {
        try {
            BooleanResponse booleanResponse = elasticsearchClient.indices()
                    .exists(builder -> builder.index(CollUtil.newArrayList(indices)));
            return booleanResponse.value();
        } catch (Exception e) {
            String s = "indices ".concat(JSON.toJSONString(indices)).concat(" isExistsIndices communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 删除索引
     *
     * @param index 索引
     * @return 返回
     */
    public static boolean deleteIndex(String index) {
        try {
            DeleteIndexResponse deleteIndexResponse = elasticsearchClient.indices()
                    .delete(builder -> builder.index(index));
            if (deleteIndexResponse.acknowledged()) {
                return Boolean.TRUE;
            } else {
                log.error("delete index {} failed", index);
                return Boolean.FALSE;
            }
        } catch (Exception e) {
            String s = "indices ".concat(index).concat(" deleteIndex communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 关闭索引
     *
     * @param index 索引
     * @return 返回
     */
    public static boolean closeIndex(String index) {
        try {
            CloseIndexResponse closeIndexResponse = elasticsearchClient.indices()
                    .close(builder -> builder.index(index));
            if (closeIndexResponse.acknowledged()) {
                return Boolean.TRUE;
            } else {
                log.error("close index {} failed", index);
                return Boolean.FALSE;
            }
        } catch (Exception e) {
            String s = "indices ".concat(index).concat(" closeIndex communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 开启索引
     *
     * @param index 索引
     * @return 返回
     */
    public static boolean openIndex(String index) {
        try {
            OpenResponse openResponse = elasticsearchClient.indices().open(builder -> builder.index(index));
            if (openResponse.acknowledged()) {
                return Boolean.TRUE;
            } else {
                log.error("open index {} failed", index);
                return Boolean.FALSE;
            }
        } catch (Exception e) {
            String s = "indices ".concat(index).concat(" openIndex communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 根据索引查询字段
     *
     * @param indices 索引
     * @return 返回
     */
    public static Map<String, List<String>> getFields(String... indices) {
        try {
            GetMappingResponse getMappingResponse = elasticsearchClient.indices()
                    .getMapping(builder -> builder.index(CollUtil.newArrayList(indices)));
            return getMappingResponse.result().entrySet().stream().collect(
                    Collectors.toMap(
                            Entry::getKey,
                            entry -> CollUtil.newArrayList(entry.getValue().mappings().properties().keySet())
                    )
            );
        } catch (Exception e) {
            String s = "indices ".concat(JSON.toJSONString(indices)).concat(" getFields communication failed");
            log.error(s, e);
            return MapUtil.newHashMap();
        }
    }

    /**
     * 批量处理公共方法
     *
     * @param bulkRequest 批量数据信息
     * @return 返回
     */
    private static boolean bulk(BulkRequest bulkRequest) {
        try {
            BulkResponse bulkResponse = elasticsearchClient.bulk(bulkRequest);
            if (bulkResponse.errors()) {
                bulkResponse.items().forEach(
                        bulkResponseItem -> log.error(
                                "bulk index {} id {} result {} errorCause {}",
                                bulkResponseItem.index(),
                                bulkResponseItem.id(),
                                bulkResponseItem.result(),
                                JSON.toJSONString(bulkResponseItem.error())
                        )
                );
                return Boolean.FALSE;
            } else {
                return Boolean.TRUE;
            }
        } catch (Exception e) {
            log.error("bulk communication failed", e);
            return Boolean.FALSE;
        }
    }

    /**
     * 插入数据，自动生成 id
     *
     * @param index    索引
     * @param document 源数据
     * @return 返回
     */
    public static String insertNoneId(String index, Object document) {
        try {
            IndexResponse indexResponse = elasticsearchClient.index(
                    builder -> builder.index(index).document(document)
            );
            return indexResponse.id();
        } catch (Exception e) {
            String s = "index ".concat(index).concat(" insertNoneId communication failed");
            log.error(s, e);
            return null;
        }
    }

    /**
     * 批量插入数据，自动生成 id
     *
     * @param index     索引
     * @param documents 源数据 list 集合
     * @param refresh   是否立即刷新
     * @return 返回
     */
    public static boolean bulkInsertNoneId(String index, List<?> documents, Refresh refresh) {
        List<BulkOperation> bulkOperations = documents.stream().map(
                document -> BulkOperation.of(
                        bulkOperation -> bulkOperation.index(
                                indexOperation -> indexOperation.index(index).document(document)
                        )
                )
        ).collect(Collectors.toList());
        return bulk(BulkRequest.of(builder -> builder.index(index).operations(bulkOperations).refresh(refresh)));
    }

    /**
     * 插入数据，手动指定 id
     *
     * @param index    索引
     * @param id       主键
     * @param document 源数据
     * @return 返回
     */
    public static boolean insertById(String index, String id, Object document) {
        try {
            CreateResponse createResponse = elasticsearchClient.create(
                    builder -> builder.index(index).id(id).document(document)
            );
            boolean flag = Result.Created == createResponse.result();
            if (!flag) {
                log.error("index {} id {} insertById communication failed", index, id);
            }
            return flag;
        } catch (Exception e) {
            String s = "create ".concat(index).concat(" id ").concat(id)
                    .concat(" insertById communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 批量插入数据，手动指定id
     *
     * @param index     索引
     * @param documents 源数据 map 集合 Map<String, ?>
     * @param refresh   是否立即刷新
     * @return 返回
     */
    public static boolean bulkInsertById(String index, Map<String, ?> documents, Refresh refresh) {
        List<BulkOperation> bulkOperations = documents.entrySet().stream().map(
                document -> BulkOperation.of(
                        bulkOperation -> bulkOperation.create(
                                builder -> builder.index(index).id(document.getKey()).document(document.getValue())
                        )
                )
        ).collect(Collectors.toList());
        return bulk(BulkRequest.of(builder -> builder.index(index).operations(bulkOperations).refresh(refresh)));
    }

    /**
     * 根据 id 更新数据，注意 document 字段要比 mapping 少或者一致，更新前后 document 可以不一样的字段
     *
     * @param index    索引
     * @param id       主键
     * @param document 源数据
     * @return 返回
     */
    public static boolean updateById(String index, String id, Object document) {
        try {
            UpdateResponse<?> updateResponse = elasticsearchClient.update(
                    builder -> builder.index(index).id(id).doc(document).docAsUpsert(Boolean.FALSE)
                            .retryOnConflict(CommonConstant.NUMBER_THREE).detectNoop(Boolean.TRUE),
                    document.getClass()
            );
            boolean flag = Result.Updated == updateResponse.result();
            if (!flag) {
                flag = Result.NoOp == updateResponse.result();
            }
            if (!flag) {
                log.error("index {} id {} updateById communication failed", index, id);
            }
            return flag;
        } catch (Exception e) {
            String s = "update ".concat(index).concat(" id ").concat(id)
                    .concat(" updateById communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 批量根据 id 更新数据，注意 document 字段要比 mapping 少或者一致，更新前后 document 可以不一样的字段
     *
     * @param index     索引
     * @param documents 源数据 map 集合 Map<String, ?>
     * @param refresh   是否立即刷新
     * @return 返回
     */
    public static boolean bulkUpdateById(String index, Map<String, ?> documents, Refresh refresh) {
        List<BulkOperation> bulkOperations = documents.entrySet().stream().map(
                document -> BulkOperation.of(
                        bulkOperation -> bulkOperation.update(
                                updateOperation -> updateOperation.index(index).id(document.getKey()).action(
                                        builder -> builder.doc(document.getValue()).docAsUpsert(Boolean.FALSE)
                                                .detectNoop(Boolean.TRUE)
                                ).retryOnConflict(CommonConstant.NUMBER_THREE)
                        )
                )
        ).collect(Collectors.toList());
        return bulk(BulkRequest.of(builder -> builder.index(index).operations(bulkOperations).refresh(refresh)));
    }

    /**
     * 根据 id 更新或新增数据，注意 document 字段要比 mapping 少或者一致，更新前后 document 可以不一样的字段
     *
     * @param index    索引
     * @param id       主键
     * @param document 源数据
     * @return 返回
     */
    public static boolean upsertById(String index, String id, Object document) {
        try {
            UpdateResponse<?> updateResponse = elasticsearchClient.update(
                    builder -> builder.index(index).id(id).doc(document).docAsUpsert(Boolean.TRUE)
                            .retryOnConflict(CommonConstant.NUMBER_THREE).detectNoop(Boolean.TRUE),
                    document.getClass()
            );
            boolean flag = Result.Updated == updateResponse.result();
            if (!flag) {
                flag = Result.NoOp == updateResponse.result();
            }
            if (!flag) {
                log.error("index {} id {} updateById communication failed", index, id);
            }
            return flag;
        } catch (Exception e) {
            String s = "update ".concat(index).concat(" id ").concat(id)
                    .concat(" upsertById communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 批量根据 id 更新或新增数据，注意 document 字段要比 mapping 少或者一致，更新前后 document 可以不一样的字段
     *
     * @param index     索引
     * @param documents 源数据 map 集合 Map<String, ?>
     * @param refresh   是否立即刷新
     * @return 返回
     */
    public static boolean bulkUpsertById(String index, Map<String, ?> documents, Refresh refresh) {
        List<BulkOperation> bulkOperations = documents.entrySet().stream().map(
                document -> BulkOperation.of(
                        bulkOperation -> bulkOperation.update(
                                updateOperation -> updateOperation.index(index).id(document.getKey()).action(
                                        builder -> builder.doc(document.getValue()).docAsUpsert(Boolean.TRUE)
                                                .detectNoop(Boolean.TRUE)
                                ).retryOnConflict(CommonConstant.NUMBER_THREE)
                        )
                )
        ).collect(Collectors.toList());
        return bulk(BulkRequest.of(builder -> builder.index(index).operations(bulkOperations).refresh(refresh)));
    }

    /**
     * 根据 id 和脚本更新数据，没有就插入，存在就更新
     *
     * @param index         索引
     * @param id            主键
     * @param source        脚本
     * @param params        参数
     * @param documentClass 修改对象类型
     * @return 返回
     */
    public static boolean scriptedUpsertById(String index, String id, String source, Map<String, ?> params,
                                             Class<?> documentClass) {
        try {
            Script painless = Script.of(
                    script -> script.inline(
                            inlineScript -> inlineScript.lang("painless").source(source).params(
                                    params.entrySet().stream().collect(Collectors.toMap(
                                            Entry::getKey,
                                            entry -> JsonData.of(entry.getValue())
                                    ))
                            )
                    )
            );
            UpdateResponse<?> updateResponse = elasticsearchClient.update(
                    builder -> builder.index(index).id(id).script(painless).scriptedUpsert(Boolean.TRUE)
                            .retryOnConflict(CommonConstant.NUMBER_THREE).detectNoop(Boolean.TRUE),
                    documentClass
            );
            boolean flag = Result.Updated == updateResponse.result();
            if (!flag) {
                flag = Result.NoOp == updateResponse.result();
            }
            if (!flag) {
                log.error("index {} id {} scriptedUpsertById communication failed", index, id);
            }
            return flag;
        } catch (Exception e) {
            String s = "update ".concat(index).concat(" id ").concat(id).concat(" source ").concat(source)
                    .concat(" scriptedUpsertById communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 根据 id 删除数据
     *
     * @param index 索引
     * @param id    主键
     * @return 返回
     */
    public static boolean deleteById(String index, String id) {
        try {
            DeleteResponse deleteResponse = elasticsearchClient.delete(builder -> builder.index(index).id(id));
            boolean flag = Result.Deleted == deleteResponse.result();
            if (!flag) {
                log.error("index {} id {} deleteById communication failed", index, id);
            }
            return flag;
        } catch (Exception e) {
            String s = "delete ".concat(index).concat(" id ").concat(id)
                    .concat(" deleteById communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 批量根据 id 删除数据
     *
     * @param index   索引
     * @param ids     主键 list 集合
     * @param refresh 是否立即刷新
     * @return 返回
     */
    public static boolean bulkDeleteById(String index, List<String> ids, Refresh refresh) {
        List<BulkOperation> bulkOperations = ids.stream().map(
                id -> BulkOperation.of(
                        bulkOperation -> bulkOperation.delete(
                                deleteOperation -> deleteOperation.index(index).id(id)
                        )
                )
        ).collect(Collectors.toList());
        return bulk(BulkRequest.of(builder -> builder.index(index).operations(bulkOperations).refresh(refresh)));
    }

    /**
     * 根据条件删除数据
     *
     * @param index 索引
     * @param query 删除条件
     * @return 返回
     */
    public static boolean deleteByQuery(String index, Query query) {
        try {
            DeleteByQueryResponse deleteByQueryResponse = elasticsearchClient.deleteByQuery(
                    builder -> builder.index(index).query(query).waitForCompletion(Boolean.TRUE)
            );
            if (Objects.isNull(deleteByQueryResponse)) {
                log.error("deleteByQuery ".concat(index).concat(" deleteByQuery communication failed"));
                return Boolean.FALSE;
            }
            if (CollUtil.isEmpty(deleteByQueryResponse.failures())) {
                return Boolean.TRUE;
            } else {
                deleteByQueryResponse.failures().forEach(bulkIndexByScrollFailure -> log.error(
                        "bulk index {} id {} errorCause {}",
                        bulkIndexByScrollFailure.index(),
                        bulkIndexByScrollFailure.id(),
                        JSON.toJSONString(bulkIndexByScrollFailure.cause())
                ));
                return Boolean.FALSE;
            }
        } catch (Exception e) {
            String s = "deleteByQuery ".concat(index).concat(" deleteByQuery communication failed");
            log.error(s, e);
            return Boolean.FALSE;
        }
    }

    /**
     * 异步根据条件删除数据
     *
     * @param index 索引
     * @param query 删除条件
     * @return 返回
     */
    public static String deleteByQueryAsync(String index, Query query) {
        try {
            CompletableFuture<DeleteByQueryResponse> completableFuture = elasticsearchAsyncClient.deleteByQuery(
                    builder -> builder.index(index).query(query).waitForCompletion(Boolean.FALSE)
                            .scrollSize(5000L).slices(Slices.of(slices -> slices.value(10)))
            );
            return completableFuture.get().task();
        } catch (Exception e) {
            String s = "deleteByQuery ".concat(index).concat(" deleteByQueryAsync communication failed");
            log.error(s, e);
            return null;
        }
    }

    /**
     * 处理 elastic 查询条件
     *
     * @param queryFilterDto 查询条件
     * @return 返回
     */
    public static Query ordinaryDealConditions(QueryFilterDTO queryFilterDto) {
        return recursiveProcessingConditions(queryFilterDto);
    }

    /**
     * 处理 elastic 查询条件，最外面包一层 filter ，不计算得分，查询速度快
     * 多次同条件查询， elastic 处理查询条件会做缓存处理，查询速度更快
     *
     * @param queryFilterDto 查询条件
     * @return 返回
     */
    public static Query filterDealConditions(QueryFilterDTO queryFilterDto) {
        Query query = recursiveProcessingConditions(queryFilterDto);
        if (Objects.isNull(query)) {
            return null;
        }
        return Query.of(builder -> builder.bool(bool -> bool.filter(query)));
    }

    /**
     * 递归处理 elastic 查询条件
     *
     * @param queryFilterDto 查询条件
     * @return 返回
     */
    private static Query recursiveProcessingConditions(QueryFilterDTO queryFilterDto) {
        Query query;
        List<Query> queries = CollUtil.newArrayList();
        BoolQuery.Builder boolQueryBuilder = new BoolQuery.Builder();
        if (Objects.isNull(queryFilterDto)) {
            return null;
        } else if (CollUtil.isNotEmpty(queryFilterDto.getAndList())) {
            queryFilterDto.getAndList().forEach(dto -> queries.add(recursiveProcessingConditions(dto)));
            boolQueryBuilder.must(queries);
            query = Query.of(builder -> builder.bool(boolQueryBuilder.build()));
        } else if (CollUtil.isNotEmpty(queryFilterDto.getOrList())) {
            queryFilterDto.getOrList().forEach(dto -> queries.add(recursiveProcessingConditions(dto)));
            boolQueryBuilder.should(queries);
            query = Query.of(builder -> builder.bool(boolQueryBuilder.build()));
        } else if (StrUtil.isNotBlank(queryFilterDto.getDealType())) {
            query = QueryFactory.getQueryHandler(queryFilterDto.getDealType()).query(queryFilterDto);
        } else {
            return null;
        }
        return query;
    }

    /**
     * 统计数量
     *
     * @param index 索引
     * @return 返回
     */
    public static long count(String index) {
        return count(index, null);
    }

    /**
     * 按条件统计数量
     *
     * @param index 索引
     * @param query 查询条件
     * @return 返回
     */
    public static long count(String index, Query query) {
        try {
            return elasticsearchClient.count(builder -> builder.index(index).query(query)).count();
        } catch (Exception e) {
            String s = "index ".concat(JSON.toJSONString(index)).concat(" count communication failed");
            log.error(s, e);
            return 0;
        }
    }

    /**
     * 分页查询
     *
     * @param elasticQueryDto 分页信息 + 查询条件
     * @param documentClass   查询对象类型
     * @param indices         索引
     * @return 返回
     */
    public static <T> SearchResponse<T> selectPage(ElasticQueryDTO elasticQueryDto, Class<T> documentClass,
                                                   String... indices) {
        return search(
                searchRequest(elasticQueryDto, filterDealConditions(elasticQueryDto.getQueryFilterDto()), indices),
                documentClass
        );
    }

    /**
     * 分页查询
     *
     * @param elasticQueryDto 分页信息
     * @param query           查询条件
     * @param documentClass   查询对象类型
     * @param indices         索引
     * @return 返回
     */
    public static <T> SearchResponse<T> selectPage(ElasticQueryDTO elasticQueryDto, Query query, Class<T> documentClass,
                                                   String... indices) {
        return search(searchRequest(elasticQueryDto, query, indices), documentClass);
    }

    /**
     * 组装 SearchRequest
     *
     * @param elasticQueryDto 分页信息
     * @param query           查询条件
     * @param indices         索引
     * @return 返回
     */
    private static SearchRequest searchRequest(ElasticQueryDTO elasticQueryDto, Query query, String... indices) {
        BigDecimal size = BigDecimal.valueOf(elasticQueryDto.getSize());
        BigDecimal from = BigDecimal.valueOf(elasticQueryDto.getCurrent()).subtract(BigDecimal.ONE).multiply(size);
        List<String> index = CollUtil.newArrayList(Arrays.stream(indices).collect(Collectors.toSet()));
        SearchRequest.Builder searchRequestBuilder = new SearchRequest.Builder().index(index).size(size.intValue())
                .query(query);
        if (from.add(size).compareTo(CommonConstant.TEN_THOUSAND) > 0
                || ArrayUtil.isNotEmpty(elasticQueryDto.getSearchAfter())) {
            List<FieldValue> fieldValues = Stream.of(elasticQueryDto.getSearchAfter()).map(JsonData::of)
                    .map(FieldValue::of).collect(Collectors.toList());
            searchRequestBuilder.from(CommonConstant.NUMBER_ZERO).searchAfter(fieldValues);
        } else {
            searchRequestBuilder.from(from.intValue());
        }
        sort(searchRequestBuilder, elasticQueryDto);
        return searchRequestBuilder.build();
    }

    /**
     * 组装排序
     *
     * @param searchSourceBuilder searchSourceBuilder
     * @param elasticQueryDto     查询条件
     */
    private static void sort(SearchRequest.Builder searchSourceBuilder, ElasticQueryDTO elasticQueryDto) {
        if (StrUtil.isBlank(elasticQueryDto.getColumn()) || StrUtil.isBlank(elasticQueryDto.getOrder())) {
            return;
        }
        List<String> columns = StrUtil.split(elasticQueryDto.getColumn(), CommonConstant.COMMA);
        List<String> orders = StrUtil.split(elasticQueryDto.getOrder(), CommonConstant.COMMA).stream()
                .map(String::toLowerCase).collect(Collectors.toList());
        if (orders.size() == 1) {
            singleOrder(columns, orders.get(0), searchSourceBuilder);
        }
        if (columns.size() != orders.size()) {
            return;
        }
        multipleOrder(columns, orders, searchSourceBuilder);
    }

    private static void singleOrder(List<String> columns, String order, SearchRequest.Builder searchSourceBuilder) {
        for (String column : columns) {
            switch (order) {
                case "asc":
                case "ascending":
                    searchSourceBuilder.sort(
                            new SortOptions.Builder().field(
                                    new FieldSort.Builder().field(column).order(SortOrder.Asc).build()
                            ).build()
                    );
                    break;
                case "desc":
                case "descending":
                    searchSourceBuilder.sort(
                            new SortOptions.Builder().field(
                                    new FieldSort.Builder().field(column).order(SortOrder.Desc).build()
                            ).build()
                    );
                    break;
                default:
                    break;
            }
        }
    }

    private static void multipleOrder(List<String> columns, List<String> orders,
                                      SearchRequest.Builder searchSourceBuilder) {
        for (int i = 0; i < columns.size(); i++) {
            switch (orders.get(i)) {
                case "asc":
                case "ascending":
                    searchSourceBuilder.sort(
                            new SortOptions.Builder().field(
                                    new FieldSort.Builder().field(columns.get(i)).order(SortOrder.Asc).build()
                            ).build()
                    );
                    break;
                case "desc":
                case "descending":
                    searchSourceBuilder.sort(
                            new SortOptions.Builder().field(
                                    new FieldSort.Builder().field(columns.get(i)).order(SortOrder.Desc).build()
                            ).build()
                    );
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * 查询
     *
     * @param searchRequest 查询条件
     * @param documentClass 查询对象类型
     * @return 返回
     */
    public static <T> SearchResponse<T> search(SearchRequest searchRequest, Class<T> documentClass) {
        try {
            return elasticsearchClient.search(searchRequest, documentClass);
        } catch (Exception e) {
            log.error("search communication failed", e);
            throw new CustomException(CustomErrorCodeEnum.ELASTIC_RETRIEVE_ERROR);
        }
    }

}