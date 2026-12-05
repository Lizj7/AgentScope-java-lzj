package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.common.PmgOdsHandOutDTO;
import com.hzbank.risk.newsagent.service.common.persistent.PmgOdsHandOutService;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Param;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 抽数配置
 *
 * @author kf0511
 * @date 2023/4/3 19:34
 */
@Tag(name = "ods抽数相关", description = "OdsHandOutController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OdsHandOutController {

    private final PmgOdsHandOutService pmgOdsHandOutService;

    /**
     * 抽数配置分页查询
     *
     * @param pageSearchDto pageSearchDto
     * @return 返回
     */
    @Operation(hidden = true)
    @PostMapping("/odsHandOut/selectPage")
    public ResultObject<PageDTO<PmgOdsHandOutDTO>> selectPage(@RequestBody PageSearchDTO pageSearchDto) {
        return ResultObject.success(pmgOdsHandOutService.selectPage(pageSearchDto));
    }

    /**
     * 新增ods抽数配置
     *
     * @param pmgOdsHandOutDto pmgOdsHandOutDto
     * @return 返回
     */
    @Operation(hidden = true)
    @PostMapping("/odsHandOut/insert")
    public ResultObject<Void> insertInfo(@RequestBody PmgOdsHandOutDTO pmgOdsHandOutDto) {
        log.info("新增ods抽数配置信息pmgOdsHandOutDto:[{}]", pmgOdsHandOutDto);
        pmgOdsHandOutService.insertInfo(pmgOdsHandOutDto);
        return ResultObject.success();
    }

    /**
     * 删除抽数配置信息
     *
     * @param id id
     * @return 返回
     */
    @Operation(hidden = true)
    @GetMapping("/odsHandOut/deleteById")
    public ResultObject<Void> delHandOut(@Param("id") String id) {
        log.info("删除抽数配置信息表id:[{}]", id);
        pmgOdsHandOutService.deleteById(id);
        return ResultObject.success();
    }

    /**
     * 修改ods抽数配置
     *
     * @param pmgOdsHandOutDto pmgOdsHandOutDto
     * @return 返回
     */
    @Operation(hidden = true)
    @PostMapping("/odsHandOut/update")
    public ResultObject<Void> updateInfo(@RequestBody PmgOdsHandOutDTO pmgOdsHandOutDto) {
        log.info("更新ods抽数配置信息");
        pmgOdsHandOutService.update(pmgOdsHandOutDto);
        return ResultObject.success();
    }

    /**
     * ods手动抽数
     *
     * @param list list
     * @return 返回
     */
    @Operation(hidden = true)
    @PostMapping("/odsHandOut/handOut")
    public ResultObject<Void> handOut(@RequestBody List<PmgOdsHandOutDTO> list) {
        log.info("ods手动抽数开始list:[{}]", list);
        return pmgOdsHandOutService.handOut(CommonConstant.CHAR_ONE, list);
    }

}
