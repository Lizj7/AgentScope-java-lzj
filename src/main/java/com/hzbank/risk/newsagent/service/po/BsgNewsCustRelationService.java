package com.hzbank.risk.newsagent.service.po;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hzbank.risk.newsagent.entity.po.BsgNewsCustRelation;

import java.util.List;

/**
 * 客户关系 Service
 */
public interface BsgNewsCustRelationService extends IService<BsgNewsCustRelation> {
    
    /**
     * 批量保存客户关系
     */
    void batchSaveRelations(List<BsgNewsCustRelation> relations);
}
