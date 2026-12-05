package com.hzbank.risk.newsagent.mapper.po;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.po.ApproveCustMainBiz;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 客户主营业务报表 Mapper
 */
@Mapper
public interface ApproveCustMainBizMapper extends BaseMapper<ApproveCustMainBiz> {

    /**
     * 查询指定日期范围内的数据
     */
    List<ApproveCustMainBiz> selectByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    /**
     * 根据协议号和客户号查询数据
     */
    List<ApproveCustMainBiz> selectByAgreementAndObj(@Param("agreementNo") String agreementNo, @Param("objNo") String objNo);
}
