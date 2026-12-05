package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.client.forest.common.BdSearchClient;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchParams;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchResponse;
import com.hzbank.risk.newsagent.dto.tripartite.bdsearch.BdSearchReturnObject;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.BdSearchService;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 百度千帆AI智能搜索服务实现
 *
 * @author cbow
 */
@Slf4j
@Service(value = "bdSearchService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class BdSearchServiceImpl implements BdSearchService {

    /**
     * 系统中文名，用于异常提示
     */
    private static final String SYSTEM = "百度千帆AI智能搜索";

    /**
     * 固定搜索引擎版本
     */
    private static final String SEARCH_SOURCE = "baidu_search_v2";

    private final BdSearchClient bdSearchClient;

    @Override
    public BdSearchReturnObject search(BdSearchRequestBody requestBody) {
        // 强制固定搜索引擎版本为 baidu_search_v2
        if (Objects.nonNull(requestBody.getParams())) {
            requestBody.getParams().setSearchSource(SEARCH_SOURCE);
        }
        log.info("百度千帆AI智能搜索请求报文：{}", JSON.toJSONString(requestBody));
        ForestResponse<BdSearchResponse> forestResponse = bdSearchClient.search(requestBody);
        return parseResponse(forestResponse, requestBody.getReqFlowNo());
    }

    /**
     * 解析响应并校验成功标识
     */
    private BdSearchReturnObject parseResponse(ForestResponse<BdSearchResponse> forestResponse, String reqFlowNo) {
        BdSearchResponse response = ErrorMessageUtils.getResultFromForestResponse(forestResponse, SYSTEM);
        if (Objects.isNull(response)) {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
        if (!StrUtil.equalsIgnoreCase(Boolean.TRUE.toString(), response.getSuccess())) {
            log.error("百度千帆AI智能搜索调用失败，reqFlowNo：{}，exceptionCode：{}，exceptionMsg：{}",
                    reqFlowNo, response.getExceptionCode(), response.getExceptionMsg());
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_ERROR, SYSTEM,
                    response.getExceptionCode(), response.getExceptionMsg());
        }
        return response.getReturnObject();
    }

}
