package com.agentscope.platform.api;

import com.agentscope.platform.common.constant.ValidationLimits;
import com.agentscope.platform.dto.CustomerRelationView;
import com.agentscope.platform.service.PlatformQueryService;

import jakarta.validation.constraints.Size;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** CustomerRelationQueryController 接口控制器，接收请求并委托业务服务。 */
@Validated
@RestController
@RequestMapping("/api/v1/customer-relations")
@lombok.RequiredArgsConstructor
public class CustomerRelationQueryController {

    private final PlatformQueryService queryService;

    /** 处理 listCustomerRelations 对应的业务逻辑。 */
    @GetMapping
    public List<CustomerRelationView> listCustomerRelations(
            @RequestParam(required = false)
                    @Size(max = ValidationLimits.MAX_SEARCH_KEYWORD_LENGTH, message = "长度超出允许范围")
                    String keyword) {
        return queryService.listCustomerRelations(keyword);
    }
}
