package com.hzbank.risk.newsagent.mapper.common;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.common.PmgSerialDef;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * @author yf014
 */
@Mapper
public interface PmgSerialDefMapper extends BaseMapper<PmgSerialDef> {

    /**
     * 根据sequence查询下一个序列值
     *
     * @param sequence sequence
     * @return 返回
     */
    Long getSequenceNextVal(@Param("sequence") String sequence);

    /**
     * 根据sequence查询下一个序列值，根据长度左边填充“0”
     *
     * @param sequence sequence
     * @param length   长度
     * @return 返回
     */
    String getLpadSequenceNextVal(@Param("sequence") String sequence, @Param("length") int length);

}
