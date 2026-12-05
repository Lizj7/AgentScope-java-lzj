package com.hzbank.risk.newsagent.mapper.platform;

import org.apache.ibatis.annotations.Mapper;

/** 数据库连通性探活 Mapper（无入参，维护在同名 XML 中）。 */
@Mapper
public interface DatabaseHealthMapper {

    /** 执行 SELECT 1 校验数据库连通性。 */
    Integer checkConnectivity();
}
