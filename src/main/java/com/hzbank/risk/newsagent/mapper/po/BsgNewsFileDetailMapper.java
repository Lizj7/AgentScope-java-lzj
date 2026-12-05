package com.hzbank.risk.newsagent.mapper.po;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.po.BsgNewsFileDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 舆情文件详情表 Mapper
 */
@Mapper
public interface BsgNewsFileDetailMapper extends BaseMapper<BsgNewsFileDetail> {
    
    /**
     * 查询待处理的记录（按协议号 + 客户编号 + 数据来源分组，取优先级最高的）
     */
    BsgNewsFileDetail selectOneToProcess();
    
    /**
     * 根据协议号、客户编号、数据来源查询记录（不按状态过滤）
     */
    BsgNewsFileDetail selectByAgreementAndCust(@Param("agreementNo") String agreementNo, @Param("custNo") String custNo, @Param("dataSource") String dataSource);
    
    /**
     * 更新文件信息和状态
     */
    int updateFileAndStatus(@Param("fileDetail") BsgNewsFileDetail fileDetail);
    
    /**
     * 更新状态为已处理
     */
    int updateStatusToProcessed(@Param("agreementNo") String agreementNo, @Param("custNo") String custNo, @Param("dataSource") String dataSource, @Param("errMsg") String errMsg);
    
    /**
     * 更新状态为异常（根据批次号）
     */
    int updateStatusToError(@Param("batNo") String batNo, @Param("errMsg") String errMsg);
    
    /**
     * 更新状态为异常（根据协议号、客户编号、数据来源）
     */
    int updateStatusToErrorByAgreementAndCust(@Param("agreementNo") String agreementNo, @Param("custNo") String custNo, @Param("dataSource") String dataSource, @Param("errMsg") String errMsg);
}
