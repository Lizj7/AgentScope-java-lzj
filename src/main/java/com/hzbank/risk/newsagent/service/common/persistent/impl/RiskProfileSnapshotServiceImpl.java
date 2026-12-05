package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustomerItem;
import com.hzbank.risk.newsagent.dto.tripartite.riskprofile.RiskProfileCustInfo;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileCustomerProjection;
import com.hzbank.risk.newsagent.mapper.platform.projection.RiskProfileExposureProjection;
import com.hzbank.risk.newsagent.service.common.persistent.RiskProfileSnapshotService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * 客户舆情排查宽表查询服务实现
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RiskProfileSnapshotServiceImpl implements RiskProfileSnapshotService {

    private final BsgNewsCustProfileSnapshotMapper riskProfileSnapshotMapper;

    @Override
    public List<RiskProfileCustomerItem> searchByIndustryKeyword(String keyword) {
        if (StrUtil.isBlank(keyword)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        // 去除首尾空白，避免传入 " 制造业 " 这类带空格的检索词导致 LIKE 匹配不到
        String trimmedKeyword = StrUtil.trim(keyword);
        log.info("客户舆情快照按行业检索词查询，keyword：{}", trimmedKeyword);
        List<RiskProfileCustomerProjection> projections = riskProfileSnapshotMapper.findByIndustryKeyword(trimmedKeyword);
        if (CollUtil.isEmpty(projections)) {
            return Collections.emptyList();
        }
        return projections.stream()
                .map(p -> RiskProfileCustomerItem.builder()
                        .custNo(p.getCustNo())
                        .custName(p.getCustName())
                        .build())
                .toList();
    }

    @Override
    public List<RiskProfileCustInfo> queryCustInfoByCustNo(String custNo) {
        if (StrUtil.isBlank(custNo)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        String trimmedCustNo = StrUtil.trim(custNo);
        log.info("客户舆情快照按客户号查询客户信息，custNo：{}", trimmedCustNo);
        List<RiskProfileExposureProjection> projections = riskProfileSnapshotMapper.queryCustInfoByCustNo(trimmedCustNo);
        if (CollUtil.isEmpty(projections)) {
            return Collections.emptyList();
        }
        return projections.stream()
                .map(p -> RiskProfileCustInfo.builder()
                        .custNo(p.getCustNo())
                        .custName(p.getCustName())
                        .industryAgg(p.getIndustryAgg())
                        .nodeName(p.getNodeName())
                        .teamName(p.getTeamName())
                        .busiType(p.getBusiType())
                        .usedAmt(p.getUsedAmt())
                        .bizLine(p.getBizLine())
                        .guarMode(p.getGuarMode())
                        .build())
                .toList();
    }
}
