package com.agentscope.platform.application;

import com.agentscope.platform.api.ApiRequestException;
import com.agentscope.platform.config.PlatformProperties;
import com.agentscope.platform.runtime.RuntimeModels.AgentDefinition;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ModelCatalogService {

    private final PlatformProperties properties;

    public ModelCatalogService(PlatformProperties properties) {
        this.properties = properties;
    }

    public ModelCatalog catalog() {
        return new ModelCatalog(properties.getLlmModel(), properties.getAvailableModels());
    }

    public AgentDefinition forTask(AgentDefinition agent, String requestedModel) {
        List<String> models = properties.getAvailableModels();
        String model = requestedModel == null || requestedModel.isBlank()
                ? models.contains(agent.modelName()) ? agent.modelName() : properties.getLlmModel()
                : requestedModel.strip();
        if (!models.contains(model)) {
            throw new ApiRequestException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Selected model is not available in LLM_MODELS: " + model);
        }
        // Copy into the session snapshot; switching this task must not edit the Agent definition.
        return new AgentDefinition(agent.id(), agent.name(), agent.systemPrompt(), model,
                agent.temperature(), agent.maxIterations(), agent.skills(), agent.mcps());
    }

    public record ModelCatalog(String defaultModel, List<String> models) {
    }
}
