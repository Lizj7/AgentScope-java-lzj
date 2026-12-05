package com.hzbank.risk.newsagent.client.forest.imageparse.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Data;

import java.util.List;

/**
 * AIGCQ005 图像识别请求中的 inputs 节点。
 * <p>
 * 包含文件列表、提示词、模型名称等字段，字段名含下划线，使用 {@link JSONField} 映射。
 *
 * @author cbow
 */
@Data
public class Aigcq005Inputs {

    /**
     * 文件列表（单图场景固定 1 个元素，每个元素为单个文件对象）
     */
    @JSONField(name = "file_lists")
    private List<Aigcq005FileItem> fileLists;

    /**
     * 提示词
     */
    private String prompt;

    /**
     * 模型名称
     */
    @JSONField(name = "model_name")
    private String modelName;

    /**
     * 原始文本，固定空字符串
     */
    @JSONField(name = "raw_text")
    private String rawText;
}
