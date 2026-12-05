package com.hzbank.risk.newsagent.constant;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class FileConstant {

    /**
     * 文件层级分隔符，统一 windows 和 linux 两种环境取值不一致的问题
     */
    public static final String FILE_SEPARATOR = "/";

    /**
     * 所有支持的文件格式
     */
    public static final Set<String> SUPPORTED_FORMATS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "pdf",
            "docx", "docm", "dotx", "dotm",
            "doc", "dot", "rtf", "odt", "ott", "wps", "wpt",
            "jpg", "jpeg", "png", "bmp", "tiff", "tif"
    )));

    /**
     * 文件状态--新增
     */
    public static final Integer FILE_INSERT = 1;

    /**
     * 文件状态--删除
     */
    public static final Integer FILE_DELETE = 2;

    /**
     * 文件状态--软删除
     */
    public static final Integer FILE_SOFT_DELETE = 3;

}
