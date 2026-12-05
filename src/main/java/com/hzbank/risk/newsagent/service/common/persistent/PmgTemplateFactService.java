package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.PmgTemplateFactDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface PmgTemplateFactService {

    /**
     * 根据模板编号查询模板要素，且按要素排序
     *
     * @param templateCode 模板编号
     * @return 返回
     */
    List<PmgTemplateFactDTO> findByTemplateCode(Long templateCode);

}
