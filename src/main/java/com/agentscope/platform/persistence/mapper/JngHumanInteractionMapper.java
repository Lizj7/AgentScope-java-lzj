package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.JngHumanInteractionEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** JngHumanInteraction 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface JngHumanInteractionMapper extends BaseMapper<JngHumanInteractionEntity> {

    /** 执行 insertInteraction，参数通过预编译绑定。 */
    int insertInteraction(Map<String, ?> parameters);

    /** 执行 suspendRun，参数通过预编译绑定。 */
    int suspendRun(Map<String, ?> parameters);

    /** 执行 lockInteraction，参数通过预编译绑定。 */
    List<JngHumanInteractionEntity> lockInteraction(Map<String, ?> parameters);

    /** 执行 respondToInteraction，参数通过预编译绑定。 */
    int respondToInteraction(Map<String, ?> parameters);

    /** 执行 loadPendingInteractions，参数通过预编译绑定。 */
    List<JngHumanInteractionEntity> loadPendingInteractions(Map<String, ?> parameters);
}
