package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.PmgMcpServerEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** PmgMcpServer 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface PmgMcpServerMapper extends BaseMapper<PmgMcpServerEntity> {

    /** 执行 findBindingServers，参数通过预编译绑定。 */
    List<PmgMcpServerEntity> findBindingServers(Map<String, ?> parameters);

    /** 执行 insertServer，参数通过预编译绑定。 */
    int insertServer(Map<String, ?> parameters);

    /** 执行 updateServer，参数通过预编译绑定。 */
    int updateServer(Map<String, ?> parameters);

    /** 执行 findAll，参数通过预编译绑定。 */
    List<PmgMcpServerEntity> findAll(Map<String, ?> parameters);

    /** 执行 findById，参数通过预编译绑定。 */
    List<PmgMcpServerEntity> findById(Map<String, ?> parameters);

    /** 执行 loadMcps，参数通过预编译绑定。 */
    List<PmgMcpServerEntity> loadMcps(Map<String, ?> parameters);

    /** 执行 findRequirementServers，参数通过预编译绑定。 */
    List<PmgMcpServerEntity> findRequirementServers(Map<String, ?> parameters);
}
