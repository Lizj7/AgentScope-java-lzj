package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileCustomerProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileExposureProjection;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** BsgNewsCustProfileSnapshot 表的 XML Mapper；SQL 统一维护在同名 XML 中。 */
@Mapper
public interface BsgNewsCustProfileSnapshotMapper extends BaseMapper<BsgNewsCustProfileSnapshotEntity> {

    /** 按行业检索词对 industry_agg 字段模糊匹配，返回去重后的客户号与客户名称。 */
    List<RiskProfileCustomerProjection> findByIndustryKeyword(@Param("keyword") String keyword);

    /** 按客户号查询该客户信息。 */
    List<RiskProfileExposureProjection> queryCustInfoByCustNo(@Param("custNo") String custNo);

    /** 按客户号集合批量查询客户画像（cust_no 为主键，一对一），用于落表前补齐字段。 */
    List<BsgNewsCustProfileSnapshotEntity> batchQueryByCustNos(@Param("custNos") List<String> custNos);
}
