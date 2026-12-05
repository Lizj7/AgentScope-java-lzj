package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.CipherService;
import com.hzbank.micro.risk.auth.check.dto.outerface.MacDTO;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class CipherUtils {

    private static CipherService cipherService;

    private CipherUtils() {
    }

    public static void setCipherService(CipherService cipherService) {
        CipherUtils.cipherService = cipherService;
    }

    /**
     * mac计算
     *
     * @param macDto 输入参数
     * @return 返回
     */
    public static String generateMac(MacDTO macDto) {
        return cipherService.generateMac(macDto);
    }

    /**
     * mac校验
     *
     * @param macDto 输入参数
     * @return 返回
     */
    public static boolean verifyMac(MacDTO macDto) {
        return cipherService.verifyMac(macDto);
    }

}
