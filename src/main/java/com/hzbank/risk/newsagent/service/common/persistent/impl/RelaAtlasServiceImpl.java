package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.client.forest.common.RelaAtlasClient;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasQueryRequest;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasResponse;
import com.hzbank.risk.newsagent.dto.tripartite.relaatlas.RelaAtlasReturnObject;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.RelaAtlasService;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Objects;

/**
 * 关联图谱查询服务实现
 *
 * @author cbow
 */
@Slf4j
@Service(value = "relaAtlasService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RelaAtlasServiceImpl implements RelaAtlasService {

    /**
     * 系统中文名，用于异常提示
     */
    private static final String SYSTEM = "关联图谱查询";

    private final RelaAtlasClient relaAtlasClient;

    @Override
    public RelaAtlasReturnObject queryRelaData(RelaAtlasQueryRequest request) {
        if (Objects.isNull(request) || StrUtil.isBlank(request.getObjId())) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // 查询层级固定为3、最小股权比例默认0.05、不剔除行外客户（0），均不对外暴露
        request.setLevel("3");
        request.setMinConProp("0.05");
        request.setMyBankFlag("0");
        log.info("关联图谱查询请求报文：{}", JSON.toJSONString(request));
        ForestResponse<RelaAtlasResponse> forestResponse = relaAtlasClient.queryRelaData(request);
        RelaAtlasResponse response = parseForestResponse(forestResponse);
        if (Objects.isNull(response)) {
            return buildEmptyResult("当前客户无关联图谱信息，无需重复调用，请继续后面的流程");
        }
        if (!Boolean.TRUE.equals(response.getSuccessed())) {
            log.error("关联图谱查询调用失败，objId：{}，exceptionCode：{}，exceptionMsg：{}",
                    request.getObjId(), response.getExceptionCode(), response.getExceptionMsg());
            return buildEmptyResult("当前客户无关联图谱信息，无需重复调用，请继续后面的流程");
        }
        return response.getReturnObject();
    }

    /**
     * 解析 Forest 响应，处理异常情况
     */
    private RelaAtlasResponse parseForestResponse(ForestResponse<RelaAtlasResponse> forestResponse) {
        try {
            return ErrorMessageUtils.getResultFromForestResponse(forestResponse, SYSTEM);
        } catch (CustomException e) {
            log.warn("关联图谱查询 Forest 调用失败，返回空数据", e);
            return null;
        }
    }

    /**
     * 构建空结果返回
     */
    private RelaAtlasReturnObject buildEmptyResult(String message) {
        String dataDate = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        return RelaAtlasReturnObject.builder()
                .nodes(new ArrayList<>())
                .edges(new ArrayList<>())
                .dataDate(dataDate)
                .level(0)
                .message(message)
                .build();
    }

}
