package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.client.forest.common.HuiYanClient;
import com.hzbank.risk.newsagent.dto.tripartite.huiyan.HuiYanResponse;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.HuiYanService;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 慧眼服务实现
 *
 * @author cbow
 */
@Slf4j
@Service(value = "huiYanService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class HuiYanServiceImpl implements HuiYanService {

    /**
     * 系统中文名，用于异常提示
     */
    private static final String SYSTEM = "慧眼";

    private final HuiYanClient huiYanClient;

    /**
     * header dataId（可配置，测试环境为 953）
     */
    @Value("${huiyan.data-id}")
    private String dataId;

    /**
     * 固定查询参数 root_type
     */
    @Value("${huiyan.root-type:securities}")
    private String rootType;

    @Override
    public HuiYanResponse getData() {
        log.info("慧眼请求：dataId={}，root_type={}", dataId, rootType);
        ForestResponse<HuiYanResponse> forestResponse = huiYanClient.getData(dataId, rootType);
        return parseResponse(forestResponse);
    }

    /**
     * 解析响应；慧眼无 success 标识，按 HTTP 状态码 + data 非空判断成功
     */
    private HuiYanResponse parseResponse(ForestResponse<HuiYanResponse> forestResponse) {
        HuiYanResponse response = ErrorMessageUtils.getResultFromForestResponse(forestResponse, SYSTEM);
        if (Objects.isNull(response) || CollUtil.isEmpty(response.getData())) {
            throw new CustomException(SystemErrorCodeEnum.OTHER_SYSTEM_NON_RETURN_ERROR, SYSTEM);
        }
        return response;
    }

}
