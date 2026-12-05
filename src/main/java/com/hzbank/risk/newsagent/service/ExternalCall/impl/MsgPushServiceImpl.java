package com.hzbank.risk.newsagent.service.ExternalCall.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.dtflys.forest.http.ForestResponse;
import com.hzbank.risk.newsagent.client.forest.common.MsgPushClient;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.BodyBusi;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.BodyPub;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.InsertTMsgInfoInputDetail;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.ListBsMsgInfo;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.OperInfo;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.MsgPushRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.MsgPushResponse;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.ReqHead;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.InitiatorInfo;
import com.hzbank.risk.newsagent.dto.tripartite.msgpush.ProviderInfo;
import com.hzbank.risk.newsagent.entity.platform.JngMessageSendRecordEntity;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.JngAgentRunMapper;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsPatrolCustomersMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatConversationMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngChatMessageMapper;
import com.hzbank.risk.newsagent.mapper.platform.JngMessageSendRecordMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.LatestTaskTitleProjection;
import com.hzbank.risk.newsagent.service.ExternalCall.MsgPushService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息推送工具服务实现：智能体任务完成后向会话发起人推送完成通知并留痕。
 * <p>
 * 本功能与 MCP 调用无关，属 utility 域；SQL 全部走 XML（不使用 BaseMapper 内置方法）。
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MsgPushServiceImpl implements MsgPushService {

    /** 消息大类编号（下游 MPSS 配置值）。 */
    private static final String MSG_BIG_CLASS_NO = "RIAG_FXPC";

    /** 消息小类编号（下游 MPSS 配置值）。 */
    private static final String MSG_SMALL_CLASS_NO = "001";

    /** 消息标题（任务完成通知模板编号，下游 MPSS 配置值）。 */
    private static final String MSG_TITLE_COMPLETED = "001";

    /** 消息标题（舆情排查任务知会模板编号，下游 MPSS 配置值，对应模板「有舆情排查任务知会您：{title}。」）。 */
    private static final String MSG_TITLE_NOTIFY_USERS = "002";

    /** 来源渠道编号。 */
    private static final String SRC_CHNL_NO = "riag";

    /** 发起方渠道号。 */
    private static final String INITR_CHNL_NO = "RIAG";

    /** 服务交易码。 */
    private static final String SERV_SYS_TRANS_CD = "MESS0001";

    /** 发送人操作员编号（系统代发，固定 system）。 */
    private static final String SEND_PERSON = "system";

    /** MPSS 成功响应码（对齐 MpssServiceImpl.MGCU_SUCCESS_CODE）。 */
    private static final String SUCCESS_CODE = "00000000000";

    /** 入参/出参 JSON 最大长度（mediumtext 上限内的安全余量，对齐 McpToolInvokeAspect）。 */
    private static final int BODY_MAX_LEN = 60000;

    /** 错误信息最大长度（对应表 error_message varchar(2000)）。 */
    private static final int ERROR_MESSAGE_MAX_LEN = 2000;

    private final MsgPushClient msgPushClient;

    private final JngChatMessageMapper chatMessageMapper;

    private final JngChatConversationMapper chatConversationMapper;

    private final JngAgentRunMapper agentRunMapper;

    private final BsgNewsPatrolCustomersMapper bsgNewsPatrolCustomersMapper;

    private final JngMessageSendRecordMapper messageSendRecordMapper;

    /**
     * 智能体任务完成后向会话发起人推送完成通知并落库留痕。
     * <p>
     * sessionId/runId 由本方法内部从数据库查询（最新成功任务的 task_session_id、该 session 最新 run），不再外部传入。
     *
     * @param conversationId 会话ID（必填）
     */
    @Override
    public void notifyTaskCompleted(String conversationId) {
        String trimmedId = requireConversationId(conversationId, "notifyTaskCompleted");

        // 查会话发起人作为接收人（当前仅一人，预留多人）
        String operNo = chatConversationMapper.findOperNoById(trimmedId);
        if (StrUtil.isBlank(operNo)) {
            log.warn("[msgPush] notifyTaskCompleted 会话发起人为空 conversationId={}，跳过推送", trimmedId);
            return;
        }

        // 查该会话下最新一笔成功智能体任务的 title、完成时间与任务会话ID
        LatestTaskTitleProjection task =
                chatMessageMapper.findLatestSucceededTask(trimmedId);
        if (task == null || StrUtil.isBlank(task.getTitle())) {
            log.warn("[msgPush] notifyTaskCompleted 未查到成功的智能体任务 conversationId={}，跳过推送", trimmedId);
            return;
        }

        // 查该任务会话下最新一笔 run 的 ID（留痕用，查不到允许为空）
        String runId = agentRunMapper.findLatestRunIdBySessionId(task.getSessionId());

        doNotify(trimmedId, task.getSessionId(), runId, task.getTitle(),
                CollUtil.newArrayList(StrUtil.trim(operNo)), MSG_TITLE_COMPLETED, true);
    }

    /**
     * 将舆情排查任务知会消息推送给指定接收人集合并落库留痕。
     * <p>
     * 消息模板「有舆情排查任务知会您：{title}。」由下游按 msgTitle 编号路由；title 由调用方直接传入。
     * sessionId 通过 uid 关联 bsg_news_patrol_customers 表查询获得。
     *
     * @param uid     报表唯一标识（必填），用于关联查询 sessionId
     * @param title   消息标题（必填），作为模板占位值
     * @param operNos 接收人操作员编号集合（必填，至少一个非空白元素；trim、去重保序）
     */
    @Override
    public void notifyTaskToUsers(String uid, String title, List<String> operNos) {
        String trimmedUid = requireUid(uid, "notifyTaskToUsers");
        String trimmedTitle = requireTitle(title, "notifyTaskToUsers");

        // 清洗接收人：trim、去空白、去重保序
        List<String> recvPersonNos = cleanOperNos(operNos);
        if (CollUtil.isEmpty(recvPersonNos)) {
            log.warn("[msgPush] notifyTaskToUsers 接收人 operNos 为空，拒绝推送 uid={}", trimmedUid);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "operNos");
        }

        // 用 uid 关联 bsg_news_patrol_customers 查 sessionId
        String sessionId = bsgNewsPatrolCustomersMapper.findSessionIdByUid(trimmedUid);
        if (StrUtil.isBlank(sessionId)) {
            log.warn("[msgPush] notifyTaskToUsers 未查到 sessionId uid={}，跳过推送", trimmedUid);
            return;
        }

        doNotify(null, sessionId, null, trimmedTitle, recvPersonNos, MSG_TITLE_NOTIFY_USERS, false);
    }

    /** conversationId 非空校验 + trim，缺失时抛参数校验异常。 */
    private String requireConversationId(String conversationId, String scene) {
        if (StrUtil.isBlank(conversationId)) {
            log.warn("[msgPush] {} conversationId 为空，拒绝推送", scene);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "conversationId");
        }
        return StrUtil.trim(conversationId);
    }

    /** uid 非空校验 + trim，缺失时抛参数校验异常。 */
    private String requireUid(String uid, String scene) {
        if (StrUtil.isBlank(uid)) {
            log.warn("[msgPush] {} uid 为空，拒绝推送", scene);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "uid");
        }
        return StrUtil.trim(uid);
    }

    /** title 非空校验 + trim，缺失时抛参数校验异常。 */
    private String requireTitle(String title, String scene) {
        if (StrUtil.isBlank(title)) {
            log.warn("[msgPush] {} title 为空，拒绝推送", scene);
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR, "title");
        }
        return StrUtil.trim(title);
    }

    /** 清洗接收人列表：逐个 trim，过滤空白，按首次出现顺序去重。 */
    private List<String> cleanOperNos(List<String> operNos) {
        if (CollUtil.isEmpty(operNos)) {
            return CollUtil.newArrayList();
        }
        return operNos.stream()
                .filter(StrUtil::isNotBlank)
                .map(StrUtil::trim)
                .distinct()
                .toList();
    }

    /**
     * 共用推送流程：组报文 → pushMessage → 判定 → 静默留痕。
     *
     * @param conversationId 会话ID（可空，知会场景无 conversationId）
     * @param sessionId      智能体任务会话ID（留痕用，可空）
     * @param runId          任务执行段ID（留痕用，可空）
     * @param title          消息标题（模板占位值）
     * @param recvPersonNos  接收人列表（已清洗，非空）
     * @param msgTitle       下游模板编号（区分不同短信模板）
     * @param withDealTime   contentExt 是否携带 dealTime 占位（完成通知模板需要，知会模板不需要）
     */
    private void doNotify(String conversationId, String sessionId, String runId,
                          String title, List<String> recvPersonNos, String msgTitle, boolean withDealTime) {
        // 1. 封装报文并调用 pushMessage
        MsgPushRequestBody body = buildRequestBody(title, recvPersonNos, msgTitle, withDealTime);
        ForestResponse<MsgPushResponse> resp;
        boolean success;
        String errorMessage = null;
        try {
            resp = msgPushClient.pushMessage(body);
            success = isSuccess(resp);
            if (!success) {
                errorMessage = extractFailMessage(resp);
                log.error("[msgPush] 推送失败 conversationId={} sessionId={} errMsg={}", conversationId, sessionId, errorMessage);
            }
        } catch (Exception e) {
            resp = null;
            success = false;
            errorMessage = e.getMessage();
            log.error("[msgPush] 推送异常 conversationId={} sessionId={}", conversationId, sessionId, e);
        }

        // 2. 留痕落库（静默模式：写库失败仅记日志，不影响主流程）
        saveQuietly(conversationId, sessionId, runId, body, resp, recvPersonNos, success, errorMessage);
    }

    /** 组装 MPSS MESS0001 请求报文：每个接收人一条明细，一次下发。 */
    private MsgPushRequestBody buildRequestBody(String title, List<String> recvPersonNos,
                                                 String msgTitle, boolean withDealTime) {
        // contentExt 为模板占位替换内容，字段类型为 String，需先转 JSON 字符串
        Map<String, String> contentExt = new LinkedHashMap<>();
        contentExt.put("title", title);
        if (withDealTime) {
            contentExt.put("dealTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern(DatePattern.NORM_DATETIME_PATTERN)));
        }
        String contentExtJson = JSON.toJSONString(contentExt);

        List<ListBsMsgInfo> listBsMsgInfo = recvPersonNos.stream()
                .map(recv -> ListBsMsgInfo.builder()
                        .recvPersonNo(recv)
                        .msgBigClassNo(MSG_BIG_CLASS_NO)
                        .msgSmallClassNo(MSG_SMALL_CLASS_NO)
                        .msgContt("")
                        .msgTitle(msgTitle)
                        .srcChnlNo(SRC_CHNL_NO)
                        .contentExt(contentExtJson)
                        // pushChnlList 无需入参（走下游配置），送空列表
                        .pushChnlList(CollUtil.newArrayList())
                        .build())
                .toList();

        InsertTMsgInfoInputDetail inputDetail = InsertTMsgInfoInputDetail.builder()
                .listBsMsgInfo(listBsMsgInfo)
                .build();
        BodyBusi bodyBusi = BodyBusi.builder().insertMsgInfoInputDetail(inputDetail).build();
        OperInfo operInfo = OperInfo.builder().alias(SEND_PERSON).operrNo(SEND_PERSON).build();
        BodyPub bodyPub = BodyPub.builder().operInfo(operInfo).build();
        ReqHead reqHead = ReqHead.builder()
                .initiatorInfo(InitiatorInfo.builder().initrChnlNo(INITR_CHNL_NO).build())
                .providerInfo(ProviderInfo.builder().servSysTransCd(SERV_SYS_TRANS_CD).build())
                .build();
        return MsgPushRequestBody.builder()
                .reqHead(reqHead)
                .bodyPub(bodyPub)
                .bodyBusi(bodyBusi)
                .build();
    }

    /** MPSS 成功判定：sysRspHead.code == 00000000000。 */
    private boolean isSuccess(ForestResponse<MsgPushResponse> resp) {
        if (resp == null || resp.getResult() == null || resp.getResult().getSysRspHead() == null) {
            return false;
        }
        return StrUtil.equals(SUCCESS_CODE, resp.getResult().getSysRspHead().getCode());
    }

    /** 提取失败原因文案（截断至 2000）。 */
    private String extractFailMessage(ForestResponse<MsgPushResponse> resp) {
        if (resp != null && resp.getResult() != null && resp.getResult().getSysRspHead() != null) {
            return truncate(StrUtil.blankToDefault(resp.getResult().getSysRspHead().getMessage(),
                    resp.getResult().getSysRspHead().getCode()), ERROR_MESSAGE_MAX_LEN);
        }
        return truncate("MPSS 响应为空", ERROR_MESSAGE_MAX_LEN);
    }

    /** 静默落库：写库失败仅记 error 日志，绝不向上抛，避免影响主流程。 */
    private void saveQuietly(String conversationId, String sessionId, String runId,
                             MsgPushRequestBody body, ForestResponse<MsgPushResponse> resp,
                             List<String> recvPersonNos, boolean success, String errorMessage) {
        JngMessageSendRecordEntity entity = new JngMessageSendRecordEntity();
        entity.setConversationId(conversationId);
        entity.setSessionId(sessionId);
        entity.setRunId(runId);
        entity.setRequestBody(truncate(JSON.toJSONString(body), BODY_MAX_LEN));
        entity.setResponseBody(resp == null ? null : truncate(JSON.toJSONString(resp.getResult()), BODY_MAX_LEN));
        entity.setSendPersonNo(SEND_PERSON);
        entity.setRecvPersonNoList(StrUtil.join(",", recvPersonNos));
        entity.setSendTime(LocalDateTime.now());
        entity.setSendStatus(success ? "success" : "failed");
        entity.setErrorMessage(truncate(errorMessage, ERROR_MESSAGE_MAX_LEN));
        entity.setCreatedAt(LocalDateTime.now());
        try {
            // XML 中 #{conversationId} 等命名参数直接绑定实体同名属性
            messageSendRecordMapper.insertRecord(entity);
        } catch (Exception e) {
            log.error("[msgPush] 留痕写入 jng_message_send_record 失败 conversationId={}", conversationId, e);
        }
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}
