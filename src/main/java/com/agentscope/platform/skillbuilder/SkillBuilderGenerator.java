package com.agentscope.platform.skillbuilder;

import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;

public interface SkillBuilderGenerator {

    BuilderTurn generate(BuilderContext context);
}
