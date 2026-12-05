package com.hzbank.risk.newsagent.enums.common;

import cn.hutool.core.util.StrUtil;

import java.util.stream.Stream;

/**
 * 模型内容码--以授信审批作业系统为例，各个系统请自行调整
 *
 * @author lishengnan
 */
@SuppressWarnings("unused")
public enum ContentIdEnum {

    /**
     * 集团授信文件
     */
    CONTENT_ID_JTSX("00000415", "集团授信文件", "group"),
    /**
     * 公司授信文件
     */
    CONTENT_ID_GSSX("00000416", "公司授信文件", "corporate"),
    /**
     * 投资产品授信文件
     */
    CONTENT_ID_TZSX("00000417", "投资产品授信文件", "invest"),
    /**
     * 担保公司授信文件
     */
    CONTENT_ID_DBSX("00000418", "担保公司授信文件", "guarantee"),
    /**
     * 批量授信文件
     */
    CONTENT_ID_PLSX("00000419", "批量授信文件", ""),
    /**
     * 关联客户交易文件
     */
    CONTENT_ID_GLGK("00000420", "关联客户交易文件", "relation"),
    /**
     * 集团文件
     */
    CONTENT_ID_JT("00000421", "集团文件", "ctre"),
    /**
     * 协议修改电子流程文件
     */
    CONTENT_ID_DZLC("00000422", "协议修改电子流程文件", ""),
    /**
     * 其它文件
     */
    CONTENT_ID_OTHER("00180001", "其它文件", ""),
    ;

    private String contentId;

    private String contentIdCn;

    private String module;

    public String getContentId() {
        return contentId;
    }

    public String getContentIdCn() {
        return contentIdCn;
    }

    public String getModule() {
        return module;
    }

    ContentIdEnum(String contentId, String contentIdCn, String module) {
        this.contentId = contentId;
        this.contentIdCn = contentIdCn;
        this.module = module;
    }

    public static ContentIdEnum getByContentId(String contentId) {
        return Stream.of(ContentIdEnum.values())
                .filter(contentIdEnum -> StrUtil.equalsIgnoreCase(contentIdEnum.getContentId(), contentId))
                .findAny().orElse(null);
    }

    public static ContentIdEnum getByModule(String module) {
        return Stream.of(ContentIdEnum.values())
                .filter(contentIdEnum -> StrUtil.equalsIgnoreCase(contentIdEnum.getModule(), module))
                .findAny().orElse(null);
    }
}
