package com.agentscope.platform.skillbuilder;

import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderContext;
import com.agentscope.platform.skillbuilder.SkillBuilderModels.BuilderTurn;

/** SkillBuilderGenerator 类型，封装当前模块的数据与行为。 */
public interface SkillBuilderGenerator {

    /** 处理 generate 对应的业务逻辑。 */
    BuilderTurn generate(BuilderContext context);
}
