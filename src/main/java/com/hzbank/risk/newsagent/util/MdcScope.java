package com.hzbank.risk.newsagent.util;

import org.slf4j.MDC;

import java.util.Map;

/** 线程本地日志上下文。即使同步嵌套或拒绝策略在提交线程执行，也恢复原快照。 */
public final class MdcScope implements AutoCloseable {
    private final Map<String, String> previous = MDC.getCopyOfContextMap();

    /** 将空快照视作无上下文，隔离工作线程上残留的字段。 */
    private MdcScope(Map<String, String> snapshot) {
        MdcUtils.setContextMap(snapshot);
    }

    /** 衍生工作继承提交线程的完整快照。 */
    public static MdcScope withSnapshot(Map<String, String> snapshot) {
        return new MdcScope(snapshot);
    }

    /** 新认领的任务只使用权威字段，不继承事件发布者的业务标识。 */
    public static MdcScope withTaskContext(String traceId, String spanId, String operNo,
            String convId, String sessionId, String runId, String jobId) {
        MdcScope scope = withSnapshot(null);
        putId(MdcUtils.TRACE_ID, traceId);
        putId(MdcUtils.SPAN_ID, spanId);
        MdcUtils.ensureTraceIds();
        putId(MdcUtils.OPER_NO, operNo);
        putId(MdcUtils.CONV_ID, convId);
        putId(MdcUtils.SESSION_ID, sessionId);
        putId(MdcUtils.RUN_ID, runId);
        putId(MdcUtils.JOB_ID, jobId);
        return scope;
    }

    /** 开启独立调度轮次。 */
    public static MdcScope newTask() {
        return withTaskContext(null, null, null, null, null, null, null);
    }

    /** MCP 回调沿用请求追踪号，并按参数补齐业务标识。 */
    public static MdcScope callback(String conversation, String session, String run) {
        MdcScope scope = withSnapshot(MDC.getCopyOfContextMap());
        MdcUtils.ensureTraceIds();
        putId(MdcUtils.CONV_ID, conversation);
        putId(MdcUtils.SESSION_ID, session);
        putId(MdcUtils.RUN_ID, run);
        return scope;
    }

    /** 仅在当前作用域写入单个合法标识，防止请求头注入日志分隔符。 */
    public static void putId(String key, String value) {
        if (value != null && value.matches("[a-zA-Z0-9_.:@-]{1,128}")) {
            MDC.put(key, value);
        }
    }

    /** 恢复进入作用域前的全部字段，包括第三方组件写入的字段。 */
    @Override
    public void close() {
        if (previous == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(previous);
        }
    }
}
