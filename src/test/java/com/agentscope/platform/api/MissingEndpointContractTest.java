package com.agentscope.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.common.constant.ErrorMessages;
import com.agentscope.platform.common.exception.ApiExceptionHandler;
import com.agentscope.platform.domain.port.DatabaseHealthPort;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 验证真实 MVC 路由缺失返回 404，健康检查正常，意外错误仍返回 500。 */
@WebMvcTest({HealthController.class, ApiExceptionHandler.class})
@ExtendWith(OutputCaptureExtension.class)
class MissingEndpointContractTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private DatabaseHealthPort databaseHealthPort;

    @ParameterizedTest
    @ValueSource(strings = {"/", "/favicon.ico", "/api/v1/not-an-endpoint"})
    void missingPathsReturn404WithoutUnexpectedErrorLog(String path, CapturedOutput output)
            throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(ErrorMessages.ENDPOINT_NOT_FOUND));
        assertThat(output.getAll()).doesNotContain("请求处理发生异常");
    }

    @Test
    void validHealthEndpointStillReturns200() throws Exception {
        mvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void unexpectedFailuresStillReturn500() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalStateException("private diagnostic"))
                .when(databaseHealthPort)
                .checkConnectivity();
        mvc.perform(get("/api/v1/health"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value(ErrorMessages.INTERNAL_ERROR));
    }
}
