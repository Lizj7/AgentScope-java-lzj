package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.PmgMcpServerEntity;

import org.apache.ibatis.annotations.Mapper;

/** pmg_mcp_server 表 Mapper：单表读写统一使用 MyBatis-Plus BaseMapper 与 Wrapper。 */
@Mapper
public interface PmgMcpServerMapper extends BaseMapper<PmgMcpServerEntity> {
}
