package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.PostService;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class PostUtils {

    private static PostService postService;

    private PostUtils() {
    }

    public static void setPostService(PostService postService) {
        PostUtils.postService = postService;
    }

    /**
     * 根据应用岗位编码获取应用岗位名称
     *
     * @param appPosCode 应用岗位编码
     * @return 返回
     */
    public static String findPosNameByAppCode(String appPosCode) {
        return postService.findPosNameByAppCode(appPosCode);
    }

    /**
     * 根据基础岗位编码获取基础岗位名称
     *
     * @param basePosCode 基础岗位编码
     * @return 返回
     */
    public static String findPosNameByBaseCode(String basePosCode) {
        return postService.findPosNameByBaseCode(basePosCode);
    }

}

