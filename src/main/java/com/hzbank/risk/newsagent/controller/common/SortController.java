package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.service.common.persistent.SortService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Tag(name = "字典表相关", description = "SortController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class SortController {

    private final SortService sortService;

    /**
     * 获取开发七部公共字典项
     *
     * @param topSort topSort
     * @return 返回
     */
    @Operation(summary = "获取开发七部公共字典项")
    @GetMapping("/sort/getSelectList")
    public ResultObject<List<SelectDTO>> getSelectList(String topSort) {
        return ResultObject.success(sortService.getSelectList(topSort));
    }

    /**
     * 获取多个开发七部公共字典项
     *
     * @param topSorts topSorts
     * @return 返回
     */
    @Operation(summary = "获取多个开发七部公共字典项")
    @GetMapping("/sort/getSelectLists")
    public ResultObject<Map<String, List<SelectDTO>>> getSelectLists(
            @RequestParam(value = "topSorts") List<String> topSorts) {
        return ResultObject.success(topSorts.stream().distinct()
                .collect(Collectors.toMap(topSort -> topSort, sortService::getSelectList)));
    }

    /**
     * 根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param selectDto 字典参数对象
     * @return 返回
     */
    @Operation(summary = "根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项")
    @PostMapping("/sort/getSingleCascadeSelect")
    public ResultObject<List<SelectDTO>> getSingleCascadeSelect(@RequestBody SelectDTO selectDto) {
        return ResultObject.success(sortService.getSingleCascadeSelect(selectDto.getTopSort(),
                selectDto.getFatherSort()));
    }

    /**
     * 根据多个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param selectDto 字典参数对象
     * @return 返回
     */
    @Operation(hidden = true)
    @PostMapping("/sort/getMultipleCascadeSelect")
    public ResultObject<List<SelectDTO>> getMultipleCascadeSelect(@RequestBody SelectDTO selectDto) {
        return ResultObject.success(sortService.getMultipleCascadeSelect(selectDto.getTopSort(),
                selectDto.getFatherSort(), selectDto.getTopDesc()));
    }

}
