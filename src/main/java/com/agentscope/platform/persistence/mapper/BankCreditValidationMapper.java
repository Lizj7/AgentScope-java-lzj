package com.agentscope.platform.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.Map;

/** 跨表查询或连接检查的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BankCreditValidationMapper {

    /** 执行 hasInvalidSnapshot，参数通过预编译绑定。 */
    Integer hasInvalidSnapshot(Map<String, ?> parameters);
}
