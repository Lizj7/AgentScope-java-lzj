package com.agentscope.platform.mcp;

import com.agentscope.platform.common.constant.ErrorMessages;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** McpArguments 类型，封装当前模块的数据与行为。 */
public final class McpArguments {

    /** 创建业务对象并返回处理结果。 */
    private McpArguments() {}

    /** 处理 requiredString 对应的业务逻辑。 */
    public static String requiredString(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_BE_A_STRING);
        }
        return text;
    }

    /** 处理 optionalString 对应的业务逻辑。 */
    public static String optionalString(
            Map<String, Object> arguments, String name, String defaultValue) {
        Object value = arguments.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_BE_A_STRING);
        }
        return text;
    }

    /** 处理 optionalInteger 对应的业务逻辑。 */
    public static int optionalInteger(
            Map<String, Object> arguments, String name, int defaultValue) {
        Object value = arguments.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_BE_AN_INTEGER);
        }
        try {
            // Number.intValue() silently truncates fractions and wraps oversized values.
            return new BigDecimal(number.toString()).intValueExact();
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT
                            + name
                            + ErrorMessages.MUST_BE_AN_INTEGER_IN_THE_32_BIT_RANGE,
                    exception);
        }
    }

    /** 处理 optionalStringList 对应的业务逻辑。 */
    public static List<String> optionalStringList(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> values)) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_BE_AN_ARRAY_OF_STRINGS);
        }
        return stringList(values, name);
    }

    /** 处理 requiredStringList 对应的业务逻辑。 */
    public static List<String> requiredStringList(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof List<?> values)) {
            throw new IllegalArgumentException(
                    ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_BE_AN_ARRAY_OF_STRINGS);
        }
        return stringList(values, name);
    }

    /** 处理 stringList 对应的业务逻辑。 */
    private static List<String> stringList(List<?> values, String name) {
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            if (!(value instanceof String text)) {
                throw new IllegalArgumentException(
                        ErrorMessages.ARGUMENT + name + ErrorMessages.MUST_CONTAIN_ONLY_STRINGS);
            }
            result.add(text);
        }
        return List.copyOf(result);
    }
}
