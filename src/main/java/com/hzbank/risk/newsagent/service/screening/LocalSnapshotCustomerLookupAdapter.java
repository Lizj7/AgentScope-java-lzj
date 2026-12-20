package com.hzbank.risk.newsagent.service.screening;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hzbank.risk.newsagent.entity.platform.BsgNewsCustProfileSnapshotEntity;
import com.hzbank.risk.newsagent.mapper.platform.BsgNewsCustProfileSnapshotMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 本地宽表降级客户查号适配器，复用本地客户模糊搜索兜底策略。
 *
 * <p>当内网 {@link LuceneCustomerLookupAdapter} 未装配时，由 {@link ScreeningAdapterConfiguration}
 * 通过 {@code @ConditionalOnMissingBean(CustomerLookupAdapter.class)} 自动注册。
 */
@Slf4j
@RequiredArgsConstructor
public class LocalSnapshotCustomerLookupAdapter implements CustomerLookupAdapter {

    private final BsgNewsCustProfileSnapshotMapper custProfileSnapshotMapper;

    /** 按客户名称模糊或客户号精确匹配本地宽表快照，返回最优客户。 */
    @Override
    public Optional<LookupResult> lookupByName(String keyword) {
        if (StrUtil.isBlank(keyword)) {
            return Optional.empty();
        }
        String trimmed = keyword.trim();
        List<BsgNewsCustProfileSnapshotEntity> rows = custProfileSnapshotMapper.selectList(
                new LambdaQueryWrapper<BsgNewsCustProfileSnapshotEntity>()
                        .select(
                                BsgNewsCustProfileSnapshotEntity::getCustNo,
                                BsgNewsCustProfileSnapshotEntity::getCustName,
                                BsgNewsCustProfileSnapshotEntity::getCustType)
                        .and(wrapper -> wrapper
                                .like(BsgNewsCustProfileSnapshotEntity::getCustName, trimmed)
                                .or()
                                .eq(BsgNewsCustProfileSnapshotEntity::getCustNo, trimmed))
                        .orderByAsc(BsgNewsCustProfileSnapshotEntity::getCustNo)
                        .last("LIMIT 20"));
        BsgNewsCustProfileSnapshotEntity matched = pickBestMatch(rows, trimmed);
        if (matched == null || StrUtil.isBlank(matched.getCustNo())) {
            return Optional.empty();
        }
        log.debug("[screening-local-lookup] 宽表兜底命中 keyword={} custNo={}", trimmed, matched.getCustNo());
        return Optional.of(new LookupResult(matched.getCustNo().trim(), StrUtil.trim(matched.getCustName())));
    }

    /** 按匹配优先级选取最优客户：客户号精确匹配 > 客户名精确匹配 > 客户名最短。 */
    private BsgNewsCustProfileSnapshotEntity pickBestMatch(
            List<BsgNewsCustProfileSnapshotEntity> rows, String keyword) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        for (BsgNewsCustProfileSnapshotEntity row : rows) {
            if (row != null && keyword.equals(row.getCustNo())) {
                return row;
            }
        }
        for (BsgNewsCustProfileSnapshotEntity row : rows) {
            if (row != null && keyword.equals(row.getCustName())) {
                return row;
            }
        }
        return rows.stream()
                .filter(row -> row != null)
                .min(Comparator.comparingInt(
                        row -> row.getCustName() == null ? Integer.MAX_VALUE : row.getCustName().length()))
                .orElse(null);
    }
}
