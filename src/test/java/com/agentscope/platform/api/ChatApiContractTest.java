package com.agentscope.platform.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agentscope.platform.api.dto.ChatDtos.ConversationView;
import com.agentscope.platform.application.ChatService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ChatController.class, ApiExceptionHandler.class})
class ChatApiContractTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ChatService service;

    @Test
    void acceptsMessagesWithoutAgentAndReturnsSnakeCase() throws Exception {
        when(service.send(eq("c1"), any())).thenReturn(new ConversationView(
                "c1", "hello", "model", "idle", null, null, List.of()));
        mvc.perform(post("/api/v1/conversations/c1/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"request_id\":\"a3d0a419-3a85-49dd-9c1d-1b3c1e2ed0a0\",\"content\":\"hello\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.model_name").value("model"))
                .andExpect(jsonPath("$.messages").isArray());
    }

    @Test
    void rejectsBlankMessagesAndMissingIdempotencyKeys() throws Exception {
        mvc.perform(post("/api/v1/conversations/c1/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        verifyNoInteractions(service);
    }
}
