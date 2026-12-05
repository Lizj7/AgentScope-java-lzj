package com.hzbank.risk.newsagent.service.common.persistent;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface PostService {

    /**
     * 根据应用岗位编码获取应用岗位名称
     *
     * @param appPosCode 应用岗位编码
     * @return 返回
     */
    String findPosNameByAppCode(String appPosCode);

    /**
     * 根据基础岗位编码获取基础岗位名称
     *
     * @param basePosCode 基础岗位编码
     * @return 返回
     */
    String findPosNameByBaseCode(String basePosCode);

}

