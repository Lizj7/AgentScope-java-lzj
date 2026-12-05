package com.hzbank.risk.newsagent.client.forest.common;

import com.dtflys.forest.annotation.BaseRequest;
import com.dtflys.forest.annotation.Get;
import com.dtflys.forest.annotation.Query;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.List;

/**
 * desc
 *
 * @author wy
 * @date 2024/8/8
 */
@BaseRequest(baseURL = "${gateway.url}/micro-risk-auth-check")
public interface SortClient {

    /**
     * 参数分类序号和参数序号--获取字典对象
     *
     * @param appName 服务名
     * @param topSort 字典名称
     * @param sortNo  字典项名称
     * @return 返回
     */
    @Get(value = "/sort/findSelectByCacheName", dataType = "json")
    ForestResponse<ResultObject<SelectDTO>> findSelectByCacheName(@Query("appName") String appName,
                                                                  @Query("topSort") String topSort,
                                                                  @Query("sortNo") String sortNo);

    /**
     * 参数分类序号和参数序号--获取字典集合对象
     *
     * @param appName 服务名
     * @param topSort 字典名称
     * @return 返回
     */
    @Get(value = "/sort/findSelectListByCacheName", dataType = "json")
    ForestResponse<ResultObject<List<SelectDTO>>> findSelectListByCacheName(@Query("appName") String appName,
                                                                            @Query("topSort") String topSort);

    /**
     * 根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param appName    服务名
     * @param topSort    字典名称
     * @param fatherSort 父级字典名称
     * @return 返回
     */
    @Get(value = "/sort/getSingleCascadeSelect", dataType = "json")
    ForestResponse<ResultObject<List<SelectDTO>>> getSingleCascadeSelect(@Query("appName") String appName,
                                                                         @Query("topSort") String topSort,
                                                                         @Query("fatherSort") String fatherSort);

    /**
     * 根据多个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param appName         服务名
     * @param topSort         字典名称
     * @param fatherSort      父级字典名称
     * @param childrenTopSort 子级字典名称
     * @return 返回
     */
    @Get(value = "/sort/getMultipleCascadeSelect", dataType = "json")
    ForestResponse<ResultObject<List<SelectDTO>>> getMultipleCascadeSelect(@Query("appName") String appName,
                                                                           @Query("topSort") String topSort,
                                                                           @Query("fatherSort") String fatherSort,
                                                                           @Query("childrenTopSort") String childrenTopSort);

}
