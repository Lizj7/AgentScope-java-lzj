package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface CipherService {

    /**
     * mac计算
     *
     * @param macDto 输入参数
     * @return 返回
     */
    String generateMac(MacDTO macDto);

    /**
     * mac校验
     *
     * @param macDto 输入参数
     * @return 返回
     */
    boolean verifyMac(MacDTO macDto);

}
