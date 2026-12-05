package com.hzbank.risk.newsagent.controller.ExternalCall;

import com.hzbank.risk.newsagent.service.ExternalCall.MsgPushService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 消息推送工具接口：智能体任务完成后通知指定用户。
 * <p>
 * 本功能与 MCP 调用无关，属 utility 域（走 SSO 正常鉴权，不在免鉴权白名单内）。
 * sessionId/runId 由 service 内部从数据库查询，不再经 header 透传。
 *
 * @author cbow
 */
@Tag(name = "工具类接口-消息推送", description = "MsgPushController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class MsgPushController {

    private final MsgPushService msgPushService;

    /**
     * 智能体任务完成后向会话发起人推送完成通知并留痕。
     *
     * @param body 请求体，含 conversationId 字段
     * @return 固定 success(true)；推送失败也已留痕，仅 conversationId 缺失时抛参数校验异常
     */
    @Operation(summary = "智能体任务完成后推送消息通知会话发起人")
    @PostMapping(value = "/utility/msgPush/notifyTaskCompleted")
    public ResultObject<Boolean> notifyTaskCompleted(@RequestBody Map<String, String> body) {
        String conversationId = body == null ? null : body.get("conversationId");
        log.info("[msgPush] notifyTaskCompleted 收到请求 conversationId={}", conversationId);
        msgPushService.notifyTaskCompleted(conversationId);
        log.info("[msgPush] notifyTaskCompleted 处理完成 conversationId={}", conversationId);
        return ResultObject.success(Boolean.TRUE);
    }

    /**
     * 将舆情排查任务知会消息推送给指定接收人集合并留痕。
     * <p>
     * 模板「有舆情排查任务知会您：{title}。」，title 由调用方直接传入。
     * sessionId 通过 uid 关联 bsg_news_patrol_customers 表查询获得。
     *
     * @param body 请求体，含 uid、title、operNos（接收人编号数组）字段
     * @return 固定 success(true)；推送失败也已留痕，uid/title/operNos 缺失时抛参数校验异常
     */
    @Operation(summary = "推送舆情排查任务知会消息给指定接收人")
    @PostMapping(value = "/utility/msgPush/notifyTaskToUsers")
    public ResultObject<Boolean> notifyTaskToUsers(@RequestBody Map<String, Object> body) {
        String uid = body == null ? null : (String) body.get("uid");
        String title = body == null ? null : (String) body.get("title");
        List<String> operNos = parseOperNos(body == null ? null : body.get("operNos"));
        log.info("[msgPush] notifyTaskToUsers 收到请求 uid={} title={} operNos={}", uid, title, operNos);
        msgPushService.notifyTaskToUsers(uid, title, operNos);
        log.info("[msgPush] notifyTaskToUsers 处理完成 uid={}", uid);
        return ResultObject.success(Boolean.TRUE);
    }

    /** 解析 operNos 入参：兼容 JSON 数组（反序列化为 List），元素统一转 String。 */
    @SuppressWarnings("unchecked")
    private List<String> parseOperNos(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return null;
        }
        return ((List<Object>) list).stream().map(String::valueOf).toList();
    }
}
