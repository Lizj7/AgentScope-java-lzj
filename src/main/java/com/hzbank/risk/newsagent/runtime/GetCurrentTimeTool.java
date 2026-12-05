package com.hzbank.risk.newsagent.runtime;

import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolResultState;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionDecision;
import io.agentscope.core.tool.ToolBase;
import io.agentscope.core.tool.ToolCallParam;

import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GetCurrentTimeTool 类型，封装当前模块的数据与行为。
 *
 * <p>为 agent 提供环境时钟：当任务涉及相对时间表述（"今日""近日""截至发稿"）或需要标注
 * 信息截止日时调用，避免模型凭空猜测日期。Clock 可注入以便单测固定时刻。
 */
public final class GetCurrentTimeTool extends ToolBase {

    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final List<String> FORMATS = List.of("datetime", "date", "iso");

    private final Clock clock;

    /** 创建业务对象并返回处理结果（使用系统默认时区时钟）。 */
    public GetCurrentTimeTool() {
        this(Clock.systemDefaultZone());
    }

    /** 创建业务对象并返回处理结果（指定时钟，便于测试）。 */
    public GetCurrentTimeTool(Clock clock) {
        super(
                ToolBase.builder()
                        .name("get_current_time")
                        .description(
                                "Return the current date and time from the runtime environment."
                                        + " Call this only when the task involves relative time"
                                        + " expressions (e.g. 'today', 'recently') or requires an"
                                        + " as-of date; do not guess dates otherwise.")
                        .inputSchema(
                                Map.of(
                                        "type", "object",
                                        "properties",
                                                Map.of(
                                                        "timezone",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "description",
                                                                                "IANA timezone id,"
                                                                                    + " default"
                                                                                    + " Asia/Shanghai."),
                                                        "format",
                                                                Map.of(
                                                                        "type", "string",
                                                                        "enum", FORMATS,
                                                                        "description",
                                                                                "Output format:"
                                                                                    + " datetime"
                                                                                    + " (default),"
                                                                                    + " date or iso.")),
                                        "required", List.of()))
                        .readOnly(true)
                        .concurrencySafe(true));
        this.clock = clock;
    }

    /** 【响应式异步工具调用 | 返回 Mono】按指定时区与格式返回当前环境时间。 */
    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam parameter) {
        Map<String, Object> input = parameter.getInput();
        ZoneId zone = parseZone(input.get("timezone"));
        ZonedDateTime now = ZonedDateTime.now(clock).withZoneSameInstant(zone);
        String format = String.valueOf(input.getOrDefault("format", "datetime"));
        if (!FORMATS.contains(format)) {
            format = "datetime";
        }
        String mainValue =
                switch (format) {
                    case "date" -> now.format(DATE_FORMATTER);
                    case "iso" -> now.format(ISO_FORMATTER);
                    default -> now.toLocalDateTime().toString();
                };
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("now", now.format(ISO_FORMATTER));
        payload.put("date", now.format(DATE_FORMATTER));
        payload.put("time", now.toLocalTime().toString());
        payload.put("weekday", weekdayName(now.getDayOfWeek()));
        payload.put("timezone", zone.getId());
        payload.put("value", mainValue);
        return Mono.just(
                ToolResultBlock.builder()
                        .id(parameter.getToolUseBlock().getId())
                        .name(getName())
                        .output(TextBlock.builder().text(toJson(payload)).build())
                        .state(ToolResultState.SUCCESS)
                        .build());
    }

    /** 【响应式异步权限校验 | 返回 Mono】时钟工具为只读元数据，默认放行。 */
    @Override
    public Mono<PermissionDecision> checkPermissions(
            Map<String, Object> input, PermissionContextState permissionContext) {
        return Mono.just(PermissionDecision.allow("Clock is read-only environment metadata."));
    }

    /** 处理 parseZone 对应的业务逻辑。 */
    private ZoneId parseZone(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return ZoneId.of("Asia/Shanghai");
        }
        try {
            return ZoneId.of(String.valueOf(value));
        } catch (RuntimeException exception) {
            return ZoneId.of("Asia/Shanghai");
        }
    }

    /** 处理 weekdayName 对应的业务逻辑。 */
    private static String weekdayName(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "Monday";
            case TUESDAY -> "Tuesday";
            case WEDNESDAY -> "Wednesday";
            case THURSDAY -> "Thursday";
            case FRIDAY -> "Friday";
            case SATURDAY -> "Saturday";
            case SUNDAY -> "Sunday";
        };
    }

    /** 处理 toJson 对应的业务逻辑。 */
    private static String toJson(Map<String, Object> payload) {
        StringBuilder builder = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            if (!first) {
                builder.append(',');
            }
            first = false;
            builder.append('"').append(entry.getKey()).append("\":\"");
            builder.append(String.valueOf(entry.getValue()).replace("\\", "\\\\").replace("\"", "\\\""));
            builder.append('"');
        }
        return builder.append('}').toString();
    }
}
