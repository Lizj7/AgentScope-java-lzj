package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustUpdownRelationEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.NewsCustUpdownRelationProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** BsgNewsCustUpdownRelation 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgNewsCustUpdownRelationMapper extends BaseMapper<BsgNewsCustUpdownRelationEntity> {

    /**
     * 按客户号列表批量查询上下游关系记录，返回完整业务字段。
     *
     * @param custNos 行内客户号列表（调用方已 trim/去空/去重）
     * @return 匹配到的全部记录
     */
    List<NewsCustUpdownRelationProjection> findByCustNos(@Param("custNos") List<String> custNos);
}
