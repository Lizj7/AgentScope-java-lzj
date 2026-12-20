package com.hzbank.risk.newsagent.util;

import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 交易日志格式化辅助：统一耗时计算与摘要截断，只保留定位所需的元数据。
 *
 * <p>不传递命令参数、报文正文或疑似凭据文本；所有方法无状态、线程安全。
 */
public final class LogSupport {

    /** 摘要最大长度（字符）。 */
    private static final int MAX_SUMMARY = 200;

    /** 疑似凭据关键字：命中时整段隐藏。 */
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?i)password|passwd|secret|token|api[-_]?key|authorization|bearer|://[^/\\s]*@");

    /** 可安全记录程序名的常见命令白名单。 */
    private static final Pattern PROGRAM = Pattern.compile(
            "(?:.*/)?(python[0-9.]*|sh|bash|ls|cat|mkdir|tar|test|rm|cp|mv|echo|pwd|find|grep|head|tail|wc|stat)");

    /** 换行、控制字符：替换为下划线，防止日志注入。 */
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}\\p{Zl}\\p{Zp}]");

    /** 日志辅助方法不持有业务状态。 */
    private LogSupport() {
    }

    /**
     * 使用单调时钟统计耗时。
     *
     * @param startNanos {@link System#nanoTime()} 起点
     * @return 从起点到当前的毫秒数
     */
    public static long costMs(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }

    /**
     * 路径、文件名和简短标识只保留单行摘要：去掉 URL 查询参数，最多 200 字符，疑似凭据整段隐藏。
     *
     * @param value 原始值
     * @return 可安全写入日志的摘要，空值返回 {@code -}
     */
    public static String summary(Object value) {
        if (value == null) {
            return "-";
        }
        String text = String.valueOf(value);
        int query = text.indexOf('?');
        text = text.substring(0, Math.min(MAX_SUMMARY, query < 0 ? text.length() : query));
        if (SENSITIVE.matcher(text).find()) {
            return "[已隐藏]";
        }
        return CONTROL.matcher(text).replaceAll("_");
    }

    /**
     * 命令仅记录白名单程序名和总长度，避免泄漏脚本、环境变量及参数。
     *
     * @param command 原始命令
     * @return 形如 {@code python3(length=128)} 的摘要
     */
    public static String command(String command) {
        if (command == null) {
            return "-";
        }
        String first = command.stripLeading().split("\\s", 2)[0];
        var program = PROGRAM.matcher(first);
        return (program.matches() ? program.group(1) : "复合或其他命令") + "(length=" + command.length() + ")";
    }

    /**
     * 异常的单行摘要：类型简名 + 截断脱敏后的消息，用于 WARN 级别不打印堆栈的场景。
     *
     * @param error 异常
     * @return 形如 {@code IOException: connection reset} 的摘要
     */
    public static String error(Throwable error) {
        if (error == null) {
            return "-";
        }
        String message = error.getMessage();
        return error.getClass().getSimpleName() + (message == null ? "" : ": " + summary(message));
    }
}
