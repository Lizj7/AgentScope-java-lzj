package com.hzbank.risk.newsagent.service.screening;

import cn.hutool.core.util.StrUtil;
import com.hzbank.micro.risk.auth.check.dto.outerface.CustSearchDTO;
import com.hzbank.risk.newsagent.dto.common.LuceneDTO;
import com.hzbank.risk.newsagent.service.common.persistent.LuceneService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 基于行内 {@link LuceneService} 的客户查号适配器实现。
 *
 * <p>内网全量编译（{@code -P!local}）且未开启 {@code platform.local-mcp-fallback=true} 时自动装配；
 * 本地开发 {@code local} profile 下由 {@code pom.xml} 精确排除编译，改由本地宽表降级实现接管。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "platform.local-mcp-fallback", havingValue = "false", matchIfMissing = true)
@RequiredArgsConstructor
public class LuceneCustomerLookupAdapter implements CustomerLookupAdapter {

    private final LuceneService luceneService;

    /** 调用行内 Lucene 搜索并取 {@code keyNos.get(0)} 最优匹配客户。 */
    @Override
    public Optional<LookupResult> lookupByName(String keyword) {
        if (StrUtil.isBlank(keyword)) {
            return Optional.empty();
        }
        String trimmed = keyword.trim();
        LuceneDTO dto = luceneService.searchCust(trimmed, "");
        if (dto == null || dto.getKeyNos() == null || dto.getKeyNos().isEmpty() || dto.getMap() == null) {
            return Optional.empty();
        }
        Object topObj = dto.getMap().get(dto.getKeyNos().get(0));
        if (topObj instanceof CustSearchDTO cust && StrUtil.isNotBlank(cust.getCustomerNo())) {
            String custNo = cust.getCustomerNo().trim();
            String custName = StrUtil.trim(cust.getCustomerName());
            log.debug("[screening-lucene] 命中客户 keyword={} custNo={}", trimmed, custNo);
            return Optional.of(new LookupResult(custNo, custName));
        }
        return Optional.empty();
    }
}
