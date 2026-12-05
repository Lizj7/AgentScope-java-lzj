package com.hzbank.risk.newsagent.mapper.po;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.po.ApproveEffectDueFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 生效协议尽调报告附件表 Mapper
 */
@Mapper
public interface ApproveEffectDueFileMapper extends BaseMapper<ApproveEffectDueFile> {

    /**
     * 查询指定日期范围内的数据
     */
    List<ApproveEffectDueFile> selectByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    /**
     * 根据协议号和客户号查询数据
     */
    List<ApproveEffectDueFile> selectByAgreementAndObj(@Param("agreementNo") String agreementNo, @Param("objNo") String objNo);
}
