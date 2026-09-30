package com.agentscope.platform.api;

import com.agentscope.platform.api.dto.CustomerRelationView;
import com.agentscope.platform.application.PlatformQueryService;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/customer-relations")
public class CustomerRelationQueryController {

    private final PlatformQueryService queryService;

    public CustomerRelationQueryController(PlatformQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<CustomerRelationView> listCustomerRelations(
            @RequestParam(required = false) @Size(max = 100) String keyword) {
        return queryService.listCustomerRelations(keyword);
    }
}
