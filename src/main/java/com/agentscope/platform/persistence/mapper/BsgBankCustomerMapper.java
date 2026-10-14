package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgBankCustomerEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgBankCustomer 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgBankCustomerMapper extends BaseMapper<BsgBankCustomerEntity> {

    /** 执行 findCustomers，参数通过预编译绑定。 */
    List<BsgBankCustomerEntity> findCustomers(Map<String, ?> parameters);
}
