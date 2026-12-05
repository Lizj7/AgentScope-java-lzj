package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface OdsService {

    /**
     * 汇聚平台-被动分发
     *
     * @param requestInfoBodyDto 被动分发参数
     * @return 返回
     */
    OdsOutputDTO handOut(RequestInfoBodyDTO requestInfoBodyDto);

}
