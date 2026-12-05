package com.hzbank.risk.newsagent.service.platform;

import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.config.platform.PlatformProperties;
import com.hzbank.risk.newsagent.runtime.RuntimeModels.AgentDefinition;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/** ModelCatalogService 业务服务，负责业务校验与流程协调。 */
@Service
@lombok.RequiredArgsConstructor
public class ModelCatalogService {

    private final PlatformProperties properties;

    /** 处理 catalog 对应的业务逻辑。 */
    public ModelCatalog catalog() {
        return new ModelCatalog(properties.getLlmModel(), properties.getAvailableModels());
    }

    /** 处理 forTask 对应的业务逻辑。 */
    public AgentDefinition forTask(AgentDefinition agent, String requestedModel) {
        List<String> models = properties.getAvailableModels();
        String model =
                requestedModel == null || requestedModel.isBlank()
                        ? models.contains(agent.modelName())
                                ? agent.modelName()
                                : properties.getLlmModel()
                        : requestedModel.strip();
        if (!models.contains(model)) {
            throw new ApiRequestException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    ErrorMessages.SELECTED_MODEL_IS_NOT_AVAILABLE_IN_LLM_MODELS + model);
        }
        // Copy into the session snapshot; switching this task must not edit the Agent definition.
        return new AgentDefinition(
                agent.id(),
                agent.name(),
                agent.systemPrompt(),
                model,
                agent.temperature(),
                agent.maxIterations(),
                agent.skills(),
                agent.mcps());
    }

    /** ModelCatalog 类型，封装当前模块的数据与行为。 */
    public record ModelCatalog(String defaultModel, List<String> models) {}
}
