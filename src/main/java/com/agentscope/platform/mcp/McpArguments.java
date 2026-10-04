package com.agentscope.platform.mcp;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class McpArguments {

    private McpArguments() {
    }

    public static String requiredString(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a string");
        }
        return text;
    }

    public static String optionalString(
            Map<String, Object> arguments,
            String name,
            String defaultValue) {
        Object value = arguments.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a string");
        }
        return text;
    }

    public static int optionalInteger(
            Map<String, Object> arguments,
            String name,
            int defaultValue) {
        Object value = arguments.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an integer");
        }
        try {
            // Number.intValue() silently truncates fractions and wraps oversized values.
            return new BigDecimal(number.toString()).intValueExact();
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Argument '" + name + "' must be an integer in the 32-bit range", exception);
        }
    }

    public static List<String> optionalStringList(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> values)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an array of strings");
        }
        return stringList(values, name);
    }

    public static List<String> requiredStringList(Map<String, Object> arguments, String name) {
        Object value = arguments.get(name);
        if (!(value instanceof List<?> values)) {
            throw new IllegalArgumentException("Argument '" + name + "' must be an array of strings");
        }
        return stringList(values, name);
    }

    private static List<String> stringList(List<?> values, String name) {
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            if (!(value instanceof String text)) {
                throw new IllegalArgumentException(
                        "Argument '" + name + "' must contain only strings");
            }
            result.add(text);
        }
        return List.copyOf(result);
    }
}
