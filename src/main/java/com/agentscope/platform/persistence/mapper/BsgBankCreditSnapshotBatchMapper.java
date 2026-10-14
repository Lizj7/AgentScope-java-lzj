package com.agentscope.platform.persistence.mapper;

import com.agentscope.platform.persistence.entity.BsgBankCreditSnapshotBatchEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/** BsgBankCreditSnapshotBatch 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgBankCreditSnapshotBatchMapper
        extends BaseMapper<BsgBankCreditSnapshotBatchEntity> {

    /** 执行 findBatches，参数通过预编译绑定。 */
    List<BsgBankCreditSnapshotBatchEntity> findBatches(Map<String, ?> parameters);
}
