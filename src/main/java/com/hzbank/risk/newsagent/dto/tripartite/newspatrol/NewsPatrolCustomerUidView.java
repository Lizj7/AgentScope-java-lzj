package com.hzbank.risk.newsagent.dto.tripartite.newspatrol;

/**
 * 排查报告条目：uid 与所属智能体任务压缩短标题一一对应。
 *
 * @param fileType 文件类型，默认 "pdf"
 */
public record NewsPatrolCustomerUidView(String uid, String title, String fileType) {

    /** 默认文件类型 pdf（含分析总结与排查客户名单的完整报告）。 */
    public static final String DEFAULT_FILE_TYPE = "pdf";

    /** 兼容旧构造：fileType 缺省时按默认值 {@link #DEFAULT_FILE_TYPE} 填充。 */
    public NewsPatrolCustomerUidView(String uid, String title) {
        this(uid, title, DEFAULT_FILE_TYPE);
    }
}
