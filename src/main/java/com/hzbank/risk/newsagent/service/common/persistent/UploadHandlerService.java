package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;

/**
 * @author yf014
 */
public interface UploadHandlerService {

    /**
     * 根据文件处理器编号获取配置信息
     *
     * @param handlerNo 文件处理器编号
     * @return 返回
     */
    UploadHandlerDTO findByHandlerNo(String handlerNo);

}
