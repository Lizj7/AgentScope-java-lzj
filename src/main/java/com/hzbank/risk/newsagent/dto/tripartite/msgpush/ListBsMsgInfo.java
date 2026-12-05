package com.hzbank.risk.newsagent.dto.tripartite.msgpush;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 消息推送（MPSS MESS0001）- 消息信息明细
 *
 * @author cbow
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "ListBsMsgInfo", description = "消息推送消息信息明细")
public class ListBsMsgInfo {

    /**
     * 消息接收人，送操作员编号或机构编号或岗位编号
     */
    @Schema(description = "消息接收人，送操作员编号或机构编号或岗位编号")
    private String recvPersonNo;

    /**
     * 消息大类类型，输入这边配置的编号
     */
    @Schema(description = "消息大类类型，输入这边配置的编号")
    private String msgBigClassNo;

    /**
     * 消息小类类型，输入这边配置的编号
     */
    @Schema(description = "消息小类类型，输入这边配置的编号")
    private String msgSmallClassNo;

    /**
     * 消息标题类型，输入这边配置的编号
     */
    @Schema(description = "消息标题类型，输入这边配置的编号")
    private String msgTitle;

    /**
     * 消息内容，使用模板时非必输
     */
    @Schema(description = "消息内容，使用模板时非必输")
    private String msgContt;

    /**
     * 业务编号，每条消息唯一
     */
    @Schema(description = "业务编号，每条消息唯一")
    private String bizNo;

    /**
     * 来源渠道，推送到 PAD 端领客系统则送 OQPD
     */
    @Schema(description = "来源渠道，推送到 PAD 端领客系统则送 OQPD")
    private String srcChnlNo;

    /**
     * 消息内容替换内容，配置使用模板替换内容时格式为 JSON 字符串：{"key1":"value1","key2":"value2"}
     */
    @Schema(description = "消息内容替换内容，配置使用模板替换内容时格式为 JSON 字符串")
    private String contentExt;

    /**
     * 个性化参数规则描述
     */
    @Schema(description = "个性化参数规则描述")
    private String ruleDesc;

    /**
     * 推送渠道集合（走配置时无须送参；同时配置和入参时以入参为准）
     * <p>
     * 多个渠道用逗号分隔；推送渠道: 0-PC 1-通知(杭易联) 2-短信 3-邮件 4-PAD 6-新柜面 8-智能语音 9-飞狼
     */
    @Schema(description = "推送渠道集合：0-PC 1-通知(杭易联) 2-短信 3-邮件 4-PAD 6-新柜面 8-智能语音 9-飞狼")
    private List<String> pushChnlList;

    /**
     * 推送渠道对应跳转 URL 地址集合
     * <p>
     * 格式：推送渠道1|URL地址1 （0-PC，1-杭易联）
     */
    @Schema(description = "推送渠道对应跳转 URL 地址集合，格式：推送渠道|URL地址")
    private List<String> callBackAddrList;

    /**
     * 个性化参数传入内容，JSON 字符串格式：{"custGrade":"A1","daysEarly":4}
     */
    @Schema(description = "个性化参数传入内容，JSON 字符串格式")
    private String extContt;

    /**
     * 消息摘要
     */
    @Schema(description = "消息摘要")
    private String msgSummary;

    /**
     * 目标机构号：发起维度是机构维度时必填
     */
    @Schema(description = "目标机构号：发起维度是机构维度时必填")
    private String objOrgNo;

    /**
     * 目标机构名称：发起维度是机构维度时必填
     */
    @Schema(description = "目标机构名称：发起维度是机构维度时必填")
    private String objOrgName;

    /**
     * 目标机构树编码：发起维度是机构维度时必填
     */
    @Schema(description = "目标机构树编码：发起维度是机构维度时必填")
    private String objOrgTreeCd;

    /**
     * 目标岗位号：发起维度是岗位维度时必填
     */
    @Schema(description = "目标岗位号：发起维度是岗位维度时必填")
    private String objPostNo;

    /**
     * 目标岗位名称：发起维度是岗位维度时必填
     */
    @Schema(description = "目标岗位名称：发起维度是岗位维度时必填")
    private String objPostName;

    /**
     * 目标岗位体系：发起维度是岗位维度时必填
     */
    @Schema(description = "目标岗位体系：发起维度是岗位维度时必填")
    private String objPostSystem;

    /**
     * 技术方法：H5、weex
     */
    @Schema(description = "技术方法：H5、weex")
    private String procMethod;

    /**
     * 穿透标识：机构或机构+岗位维度时是否需要穿透查询对应下的人员信息，0-不穿透，1-穿透
     */
    @Schema(description = "穿透标识：0-不穿透，1-穿透")
    private String penetrateFlag;

    /**
     * 邮件发送人信息枚举值（使用单独提供的邮箱时需事先定义后提供），默认使用事项公共邮箱；
     * 云杉系统：YUNSHANEMAIL；OA 系统：OAEMAIL
     */
    @Schema(description = "邮件发送人信息枚举值，如 YUNSHANEMAIL、OAEMAIL")
    private String emailSenderNick;

    /**
     * 邮件标题
     */
    @Schema(description = "邮件标题")
    private String emailTitle;

    /**
     * 邮件内容
     */
    @Schema(description = "邮件内容")
    private String emailContt;

    /**
     * 邮件附件批次号，有附件时送，无附件时可不送
     */
    @Schema(description = "邮件附件批次号")
    private String emailBatchId;

    /**
     * 操作员类型：SSO-SSO 操作员，SWANS-新柜面操作员，SSOFL-飞狼渠道 SSO 操作员，ALLFL-推指定人到飞狼（行内+行外）
     */
    @Schema(description = "操作员类型：SSO/SWANS/SSOFL/ALLFL")
    private String operType;

    /**
     * 推送短信提醒或智能语音时自定义手机号码
     */
    @Schema(description = "推送短信提醒或智能语音时自定义手机号码")
    private String phonoNo;

    /**
     * 消息发起人编号，推送飞狼渠道时送雪狼账号（拼音）
     */
    @Schema(description = "消息发起人编号，推送飞狼渠道时送雪狼账号（拼音）")
    private String issuePersonNo;

    /**
     * 消息发送时间：yyyy-MM-dd HH:mm:ss
     */
    @Schema(description = "消息发送时间：yyyy-MM-dd HH:mm:ss")
    private String msgSendTime;

    /**
     * 消息有效日期：yyyy-MM-dd
     */
    @Schema(description = "消息有效日期：yyyy-MM-dd")
    private String msgValidDate;

    /**
     * 消息失效日期：yyyy-MM-dd
     */
    @Schema(description = "消息失效日期：yyyy-MM-dd")
    private String msgInvalidDate;

}
