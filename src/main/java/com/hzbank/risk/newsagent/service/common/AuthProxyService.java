package com.hzbank.risk.newsagent.service.common;

import com.hzbank.micro.risk.auth.check.dto.outerface.CustSearchDTO;
import com.hzbank.risk.newsagent.util.ResultObject;

import java.util.List;

/**
 * 简化版 AuthProxyService - 仅支持定时任务功能
 */
public interface AuthProxyService {

    /**
     * 搜索客户列表（用于舆情客户关系同步）
     * @param keyword 关键词（公司名称）
     * @return 客户搜索结果
     */
    ResultObject<List<CustSearchDTO>> searchCustList(String keyword);
}
