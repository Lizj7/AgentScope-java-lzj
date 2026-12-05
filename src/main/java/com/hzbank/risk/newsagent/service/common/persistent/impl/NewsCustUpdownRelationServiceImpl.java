package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.dto.tripartite.newsupdown.NewsCustUpdownRelationItem;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustUpdownRelationMapper;
import com.hzbank.risk.newsagent.mapper.platform.projection.NewsCustUpdownRelationProjection;
import com.hzbank.risk.newsagent.service.common.persistent.NewsCustUpdownRelationService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 客户上下游关系查询服务实现
 *
 * @author cbow
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NewsCustUpdownRelationServiceImpl implements NewsCustUpdownRelationService {

    /** 客户类型字典：1 个人，2 企业。未知值统一返回 "未知"。 */
    private static final Map<Integer, String> CUST_TYPE_NAMES = new LinkedHashMap<>();

    /** 上下游类型字典：0 上游供应商，1 下游客户。 */
    private static final Map<Integer, String> RELATION_TYPE_NAMES = new LinkedHashMap<>();

    /** 占比类型字典：0 供应占比，1 销售占比。 */
    private static final Map<Integer, String> RATIO_TYPE_NAMES = new LinkedHashMap<>();

    private static final String UNKNOWN_NAME = "未知";

    static {
        CUST_TYPE_NAMES.put(1, "个人");
        CUST_TYPE_NAMES.put(2, "企业");
        RELATION_TYPE_NAMES.put(0, "上游供应商");
        RELATION_TYPE_NAMES.put(1, "下游客户");
        RATIO_TYPE_NAMES.put(0, "供应占比");
        RATIO_TYPE_NAMES.put(1, "销售占比");
    }

    private final BsgNewsCustUpdownRelationMapper newsCustUpdownRelationMapper;

    @Override
    public List<NewsCustUpdownRelationItem> queryByCustNos(List<String> custNos) {
        // trim + 去空 + 去重；保持传入顺序（LinkedHashSet）以便结果稳定
        List<String> cleaned = (custNos == null ? Collections.<String>emptyList() : custNos).stream()
                .filter(StrUtil::isNotBlank)
                .map(StrUtil::trim)
                .distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(cleaned)) {
            throw new CustomException(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR);
        }
        log.info("客户上下游关系按客户号批量查询，custNos：{}", cleaned);
        List<NewsCustUpdownRelationProjection> projections = newsCustUpdownRelationMapper.findByCustNos(cleaned);
        if (CollUtil.isEmpty(projections)) {
            return Collections.emptyList();
        }
        return projections.stream()
                .map(p -> NewsCustUpdownRelationItem.builder()
                        .id(p.getId())
                        .custName(p.getCustName())
                        .custNo(p.getCustNo())
                        .custType(p.getCustType())
                        .custTypeName(CUST_TYPE_NAMES.getOrDefault(p.getCustType(), UNKNOWN_NAME))
                        .relatedCompanyName(p.getRelatedCompanyName())
                        .relatedCompanyCustNo(p.getRelatedCompanyCustNo())
                        .relationType(p.getRelationType())
                        .relationTypeName(RELATION_TYPE_NAMES.getOrDefault(p.getRelationType(), UNKNOWN_NAME))
                        .ratioType(p.getRatioType())
                        .ratioTypeName(RATIO_TYPE_NAMES.getOrDefault(p.getRatioType(), UNKNOWN_NAME))
                        .ratioValue(p.getRatioValue())
                        .createTime(p.getCreateTime())
                        .updateTime(p.getUpdateTime())
                        .build())
                .toList();
    }
}
