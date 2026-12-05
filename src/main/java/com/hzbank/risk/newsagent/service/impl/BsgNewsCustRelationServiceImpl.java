package com.hzbank.risk.newsagent.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hzbank.risk.newsagent.entity.po.BsgNewsCustRelation;
import com.hzbank.risk.newsagent.mapper.po.BsgNewsCustRelationMapper;
import com.hzbank.risk.newsagent.service.po.BsgNewsCustRelationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 客户关系 Service 实现
 */
@Slf4j
@Service
public class BsgNewsCustRelationServiceImpl extends ServiceImpl<BsgNewsCustRelationMapper, BsgNewsCustRelation> implements BsgNewsCustRelationService {
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveRelations(List<BsgNewsCustRelation> relations) {
        if (relations != null && !relations.isEmpty()) {
            baseMapper.batchInsert(relations);
            log.info("批量保存客户关系成功，数量：{}", relations.size());
        }
    }
}
