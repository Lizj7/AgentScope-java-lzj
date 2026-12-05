package com.hzbank.risk.newsagent.controller.common;

import com.hzbank.risk.newsagent.client.feign.common.NodeFeignService;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.OrgnzationTreeDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.TreeDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author yf014
 */
@Tag(name = "机构相关", description = "NodeController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class NodeController {

    private final OperBaseInfo operBaseInfo;

    private final NodeFeignService nodeFeignService;

    /**
     * 获取机构树
     *
     * @param orgnzationTreeDto orgnzationTreeDto
     * @return 返回
     */
    @Operation(summary = "获取机构树")
    @PostMapping("/node/getNodeTree")
    public ResultObject<List<TreeDTO>> getNodeTree(@RequestBody OrgnzationTreeDTO orgnzationTreeDto) {
        orgnzationTreeDto.setCurrentNodeNo(operBaseInfo.getNodeNo());
        return nodeFeignService.findOrgnzationTree(orgnzationTreeDto);
    }

}
