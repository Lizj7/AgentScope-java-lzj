package com.hzbank.risk.newsagent.service.common.persistent;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface PmgSerialDefService {

    /**
     * 根据sequence获取序列号
     *
     * @param sequence sequence
     * @return 返回
     */
    Long getSerialNo(String sequence);

    /**
     * 根据sequence和要素值生成序列号
     *
     * @param sequence  sequence
     * @param factValue 要素值
     * @return 返回
     */
    String getComplexSerialNo(String sequence, String... factValue);

}
