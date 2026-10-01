package com.agentscope.platform.api.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RuntimeRequests {

    private RuntimeRequests() {
    }

    public record SessionCreateRequest(
            @NotBlank String agentId,
            @NotBlank @Size(max = 100000) String inputText) {
    }

    public record RunCreateRequest(
            @NotBlank String agentId,
            @NotBlank @Size(max = 100000) String inputText) {
    }

    public record HumanInteractionResponse(@NotNull JsonNode response) {
    }
}
