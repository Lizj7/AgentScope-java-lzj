package com.agentscope.platform.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;

class McpArgumentsTest {

    @Test
    void shouldAcceptExactIntegersAndDefaultOnlyForAbsentValues() {
        assertThat(McpArguments.optionalInteger(Map.of(), "limit", 20)).isEqualTo(20);
        for (Number value : List.of(3, 3L, 3.0, new BigDecimal("3.000"), BigInteger.valueOf(3))) {
            assertThat(McpArguments.optionalInteger(Map.of("limit", value), "limit", 20))
                    .isEqualTo(3);
        }
        assertThat(McpArguments.optionalInteger(Map.of("limit", Integer.MAX_VALUE), "limit", 20))
                .isEqualTo(Integer.MAX_VALUE);
        assertThat(McpArguments.optionalInteger(Map.of("limit", Integer.MIN_VALUE), "limit", 20))
                .isEqualTo(Integer.MIN_VALUE);
    }

    @Test
    void shouldRejectFractionsOverflowAndNonFiniteValuesInsteadOfCoercingThem() {
        for (Object value :
                List.of(
                        1.5,
                        new BigDecimal("2.00000000000000000001"),
                        4_294_967_297L,
                        new BigInteger("999999999999999999999"),
                        Double.NaN,
                        Double.POSITIVE_INFINITY,
                        "3")) {
            assertThatThrownBy(
                            () -> McpArguments.optionalInteger(Map.of("limit", value), "limit", 20))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("整数");
        }
    }
}
