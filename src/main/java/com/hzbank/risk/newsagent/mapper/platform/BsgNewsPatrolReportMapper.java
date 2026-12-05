package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsPatrolReportEntity;
import org.apache.ibatis.annotations.Mapper;

/** BsgNewsPatrolReport 表的 Mapper；插入依赖 MyBatis-Plus BaseMapper（自增主键回填）。 */
@Mapper
public interface BsgNewsPatrolReportMapper extends BaseMapper<BsgNewsPatrolReportEntity> {
}
