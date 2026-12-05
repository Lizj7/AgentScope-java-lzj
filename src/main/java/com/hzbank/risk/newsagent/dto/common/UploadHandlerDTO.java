package com.hzbank.risk.newsagent.dto.common;

import com.hzbank.risk.newsagent.enums.common.ContentIdEnum;
import lombok.Data;
import lombok.ToString;

import java.util.Map;

/**
 * @author yf014
 */
@Data
@ToString
@SuppressWarnings("unused")
public class UploadHandlerDTO {

    /**
     * 处理器编号
     */
    private String handlerNo;

    /**
     * 模块名
     */
    private String module;

    /**
     * 上传路径
     */
    private String uploadPath;

    /**
     * 上传文件最大大小: byte
     */
    private Long maxUploadSize;

    /**
     * 文件存储目录
     */
    private String diskStore;

    /**
     * 上传参数
     */
    private Map<String, Object> params;

    /**
     * 内容码（由内容管理系统的模型内容提供，与本系统文件上传业务场景映射）
     */
    private ContentIdEnum contentIdEnum;

}
