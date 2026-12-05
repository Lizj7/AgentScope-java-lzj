package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.tripartite.huiyan.HuiYanResponse;

/**
 * 慧眼服务
 *
 * @author cbow
 */
@SuppressWarnings("unused")
public interface HuiYanService {

    /**
     * 查询热门消息数据（原样透传全部 data 板块）
     *
     * @return 慧眼响应
     */
    HuiYanResponse getData();

}
