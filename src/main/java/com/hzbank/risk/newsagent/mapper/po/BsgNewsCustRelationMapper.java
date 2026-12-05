package com.hzbank.risk.newsagent.mapper.po;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.po.BsgNewsCustRelation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 客户关系 Mapper
 */
@Mapper
public interface BsgNewsCustRelationMapper extends BaseMapper<BsgNewsCustRelation> {
    
    /**
     * 批量插入客户关系
     */
    int batchInsert(@Param("list") List<BsgNewsCustRelation> list);
}
