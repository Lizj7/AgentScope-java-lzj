package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.dto.common.LuceneDTO;
import com.hzbank.risk.newsagent.service.common.persistent.LuceneService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OrgnzationTreeDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author yf014
 */
@Tag(name = "模糊查询相关", description = "LuceneController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LuceneController {

    private final LuceneService luceneService;

    @Operation(summary = "操作员查询")
    @Parameters({
            @Parameter(name = "keyword", description = "操作员匹配信息", required = true),
            @Parameter(name = "nodeNo", description = "限定机构号")
    })
    @GetMapping(value = "/lucene/searchOper")
    public ResultObject<LuceneDTO> searchOper(String keyword, String nodeNo) {
        return ResultObject.success(luceneService.searchOper(keyword, nodeNo));
    }

    @Operation(summary = "操作员查询")
    @Parameters({
            @Parameter(name = "keyword", description = "操作员匹配信息", required = true),
            @Parameter(name = "nodeNo", description = "限定机构号")
    })
    @GetMapping(value = "/lucene/searchOperList")
    public ResultObject<List<OperBaseInfoDTO>> searchOperList(String keyword, String nodeNo) {
        return ResultObject.success(luceneService.searchOperList(keyword, nodeNo));
    }

    @Operation(summary = "客户查询")
    @Parameters({
            @Parameter(name = "keyword", description = "客户匹配信息", required = true),
            @Parameter(name = "custType", description = "默认不传匹配全部客户，也可限定客户类型（00-对私，01-对公）")
    })
    @GetMapping(value = "/lucene/searchCust")
    public ResultObject<LuceneDTO> searchCust(String keyword, String custType) {
        return ResultObject.success(luceneService.searchCust(keyword, custType));
    }

    @Operation(summary = "机构查询")
    @PostMapping(value = "/lucene/searchNode")
    public ResultObject<LuceneDTO> searchNode(@RequestBody OrgnzationTreeDTO orgnzationTreeDto) {
        return ResultObject.success(luceneService.searchNode(orgnzationTreeDto));
    }

    @Operation(summary = "应用岗位查询")
    @Parameter(name = "keyword", description = "应用岗位匹配信息", required = true)
    @GetMapping(value = "/lucene/searchPost")
    public ResultObject<LuceneDTO> searchPost(String keyword) {
        return ResultObject.success(luceneService.searchPost(keyword));
    }

    @Operation(summary = "产品查询")
    @Parameter(name = "keyword", description = "产品匹配信息", required = true)
    @GetMapping("/lucene/searchProduct")
    public ResultObject<LuceneDTO> searchProduct(String keyword) {
        return ResultObject.success(luceneService.searchProduct(keyword));
    }

    @Operation(summary = "核算网点查询")
    @Parameter(name = "keyword", description = "核算网点匹配信息", required = true)
    @GetMapping("/lucene/searchNodeArea")
    public ResultObject<LuceneDTO> searchNodeArea(String keyword) {
        return ResultObject.success(luceneService.searchNodeArea(keyword));
    }

    @Operation(summary = "授信投资产品查询")
    @Parameter(name = "keyword", description = "授信投资产品匹配信息", required = true)
    @GetMapping("/lucene/searchCreditProduct")
    public ResultObject<LuceneDTO> searchCreditProduct(String keyword) {
        return ResultObject.success(luceneService.searchCreditProduct(keyword));
    }

    @Operation(summary = "集团查询")
    @Parameters({
            @Parameter(name = "keyword", description = "集团匹配信息", required = true),
            @Parameter(name = "custCycleType", description = "默认不传匹配全部集团，也可限定集团类型（1-集团，2-关联圈）")
    })
    @GetMapping("/lucene/searchGroup")
    public ResultObject<LuceneDTO> searchGroup(String keyword, String custCycleType) {
        return ResultObject.success(luceneService.searchGroup(keyword, custCycleType));
    }

    @Operation(summary = "菜单查询")
    @Parameter(name = "keyword", description = "菜单匹配信息", required = true)
    @GetMapping("/lucene/searchMenu")
    public ResultObject<LuceneDTO> searchMenu(String keyword) {
        return ResultObject.success(luceneService.searchMenu(keyword));
    }

}
