package com.agentscope.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.agentscope.platform.persistence.support.JsonColumnMapper;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataRetrievalFailureException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

class JsonColumnMapperTest {

    private JsonColumnMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new JsonColumnMapper(new ObjectMapper());
    }

    @Test
    void shouldPreserveJsonObjectsAndArrays() {
        assertThat(mapper.objectNode("{\"is_simulated\":true}").get("is_simulated").asBoolean())
                .isTrue();
        assertThat(mapper.stringList("[\"search_customers\",\"get_relation_path\"]"))
                .isEqualTo(List.of("search_customers", "get_relation_path"));
        assertThat(mapper.stringMap("{\"TOKEN\":\"TOKEN_ENV\"}"))
                .isEqualTo(Map.of("TOKEN", "TOKEN_ENV"));
    }

    @Test
    void shouldReadJsonReturnedAsBytesByJdbcDriver() {
        byte[] value = "[\"tool_a\"]".getBytes(StandardCharsets.UTF_8);

        assertThat(mapper.stringList(value)).containsExactly("tool_a");
    }

    @Test
    void shouldRejectAnUnexpectedJsonShape() {
        assertThatThrownBy(() -> mapper.objectNode("[]"))
                .isInstanceOf(DataRetrievalFailureException.class)
                .hasMessage("数据库字段应为 JSON 对象");
    }
}
