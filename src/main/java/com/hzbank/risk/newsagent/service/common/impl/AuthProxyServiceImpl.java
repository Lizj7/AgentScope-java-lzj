package com.hzbank.risk.newsagent.service.common.impl;

import com.hzbank.micro.risk.auth.check.dto.outerface.CustSearchDTO;
import com.hzbank.risk.newsagent.service.common.AuthProxyService;
import com.hzbank.risk.newsagent.client.feign.common.LuceneFeignService;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 简化版 AuthProxyService - 仅支持定时任务功能
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class AuthProxyServiceImpl implements AuthProxyService {

    private final LuceneFeignService luceneFeignService;

    @Override
    public ResultObject<List<CustSearchDTO>> searchCustList(String keyword) {
        try {
            // 调用 lucene 搜索客户
            return luceneFeignService.searchCust(keyword, "");
        } catch (Exception e) {
            log.error("搜索客户失败：{}", keyword, e);
            return ResultObject.fail(-1, "搜索客户失败：" + e.getMessage());
        }
    }
}
