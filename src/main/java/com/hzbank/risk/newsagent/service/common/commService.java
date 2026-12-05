package com.hzbank.risk.newsagent.service.common;

import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

/**
 * 自定义翻译逻辑处理
 *
 * @author kf0101
 */
public interface commService {

    /**
     * 风险字典表单个字典项查询
     *
     * @param topSort 字典编码
     * @param sortNo  字典项编码
     * @return 返回
     */
    SelectDTO getRiskSort(String topSort, String sortNo);

    /**
     * 风险字典表单个字典项翻译
     *
     * @param topSort 字典编码
     * @param sortNo  字典项编码
     * @return 返回
     */
    String getRiskSortName(String topSort, String sortNo);

}
