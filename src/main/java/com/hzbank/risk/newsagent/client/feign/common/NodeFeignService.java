package com.hzbank.risk.newsagent.client.feign.common;

import com.hzbank.risk.newsagent.client.feign.common.fallback.NodeFeignServiceImpl;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OrgnzationTreeDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.TreeDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author yf014
 */
@FeignClient(contextId = "nodeFeignService", value = "micro-risk-auth-check", fallbackFactory = NodeFeignServiceImpl.class)
public interface NodeFeignService {

    /**
     * 获取机构树
     * 机构树查询时，机构号取id，id为空取nodeNo，
     * nodeNo为空operNo不为空根据operNo查询，机构号取operNo的机构的父级机构号，如果operNo的机构为总行，机构号赋值为空，
     * 机构号为空且isLimitAuth为true取currentNodeNo，此时showFatherNode生效
     * 机构号为空且isLimitAuth为false取全行机构树，机构号不为空，取此机构号的机构树，此时rootShow和isNodeBusiness生效
     *
     * @param orgnzationTreeDto 查询机构树参数对象
     * @return 返回
     */
    @PostMapping(value = "/node/findOrgnzationTree")
    @ResponseBody
    ResultObject<List<TreeDTO>> findOrgnzationTree(@RequestBody OrgnzationTreeDTO orgnzationTreeDto);

    /**
     * 根据机构编号返回由这个机构作为根节点的机构树状结构
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findNodeTreeByNodeNo")
    @ResponseBody
    ResultObject<NodeInfoDTO> findNodeTreeByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号获取机构基本信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findNodeByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findNodeByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号获取机构名称
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findNodeNameByNodeNo")
    @ResponseBody
    ResultObject<String> findNodeNameByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所属的一级分行信息，如果该机构本身是一级分行，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的一级分行，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findFirstBankByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findFirstBankByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所属的辖区信息，如果该机构本身是辖区，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的辖区，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findFirstBankAreaByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findFirstBankAreaByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所属的直销机构信息，如果该机构本身是直销机构，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的直销机构，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findDirectSaleByNodeNo")
    ResultObject<NodeBaseInfoDTO> findDirectSaleByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所属的总行一级部室信息，如果该机构本身是总行一级部室，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的总行一级部室，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findHeadFirstLevelNodeNo")
    ResultObject<NodeBaseInfoDTO> findHeadFirstLevelNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 获取机构对应的上级机构（总行一级部室、一级分行、辖区、直销机构）的机构信息，不存在返回 null
     *
     * @param nodeNo   机构号
     * @param priority 非总行部室和杭州地区时，获取机构的优先度（0：一级分行优先，1：辖区或直销机构优先）
     * @return 返回
     */
    @GetMapping("/node/findSuperiorOrgan")
    ResultObject<NodeBaseInfoDTO> findSuperiorOrgan(@RequestParam("nodeNo") String nodeNo,
                                                    @RequestParam("priority") String priority);

    /**
     * 获取机构对应的一级分行或辖区或直销机构的机构信息，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    @GetMapping("/node/findFirstBankOrFirstBankAreaByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findFirstBankOrFirstBankAreaByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 获取机构对应的辖区或一级分行或直销机构的机构信息，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    @GetMapping("/node/findBankAreaOrFirstBankByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findBankAreaOrFirstBankByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 取机构对应的总行一级部室或一级分行或辖区或直销机构的机构号，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    @GetMapping("/node/findFirstBankOrJurisdictionByNodeNo")
    @ResponseBody
    ResultObject<String> findFirstBankOrJurisdictionByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构直接下属的团队信息，如果查找结果为空则返回空集合，
     * 如果查找机构为总行（00000000）或总行部室（01000000），则返回总行一级部室和总行二级部室
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findChildTeamsByNodeNo")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findChildTeamsByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构的父机构信息，如果该机构或父机构不存在，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findFatherNode")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findFatherNode(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构的上级分行(机构类型代码：101)信息，如果查找结果为空，返回 null
     * 当请求的机构号本身为分行时，返回本身
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findBranchByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findBranchByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 据机构号查找该机构的上级支行(机构类型代码：121)信息，如果查找结果为空，返回 null
     * 当请求的机构号本身为辖属支行时，返回本身
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findFatherSubbranchByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findFatherSubbranchByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构类型获取对应的类型名称，如果查找结果为空，返回 null
     *
     * @param nodeType 机构类型
     * @return 返回
     */
    @GetMapping("/node/findNodeTypeName")
    @ResponseBody
    ResultObject<String> findNodeTypeName(@RequestParam("nodeType") String nodeType);

    /**
     * 据机构号查找该机构的下级支行(机构类型代码：121)信息，如果查找结果为空，返回空的列表，
     * 当请求的机构号本身为支行时，返回结果会包含该支行
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findSubbranchByNodeNo")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findSubbranchByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 判断childNo(下级)和fatherNo(上级)是否存在层级关系，检查的层级向上追溯到分行(机构类型：101)
     * 1.如果存在层级关系，返回 true，否则返回 false
     * 2.当层级向上追溯到分行(机构类型：101)，childNo 和 fatherNo 依然不存在层级关系时，返回 false
     *
     * @param childNo  下级机构
     * @param fatherNo 上级机构
     * @return 返回
     */
    @GetMapping("/node/isParentRelation")
    @ResponseBody
    ResultObject<Boolean> isParentRelation(@RequestParam("childNo") String childNo,
                                           @RequestParam("fatherNo") String fatherNo);

    /**
     * 判断机构号是否属于总行，如果请求的机构属于总行，返回 true，否则返回 false
     * 1.机构类型代码：000、001、002
     * 2.总行票据池业务中心和总行部室_投资银行部_投融发展部的所有子机构
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isNodeOfHeadOffice")
    @ResponseBody
    ResultObject<Boolean> isNodeOfHeadOffice(@RequestParam("nodeNo") String nodeNo);

    /**
     * 判断机构是否是分行(机构代码：101), 如果请求的机构是分行，返回 true
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isBranch")
    @ResponseBody
    ResultObject<Boolean> isBranch(@RequestParam("nodeNo") String nodeNo);

    /**
     * 判断机构是否是支行(机构代码：121), 如果请求的机构是支行，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isSubbranch")
    @ResponseBody
    ResultObject<Boolean> isSubbranch(@RequestParam("nodeNo") String nodeNo);

    /**
     * 判断机构是否是辖区(机构代码：111), 如果请求的机构是辖区，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isAreaBank")
    @ResponseBody
    ResultObject<Boolean> isAreaBank(@RequestParam("nodeNo") String nodeNo);

    /**
     * 判断机构是否是直销机构(机构代码：400), 如果请求的机构是直销机构，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isDirectSale")
    @ResponseBody
    ResultObject<Boolean> isDirectSale(@RequestParam String nodeNo);

    /**
     * 判断机构是否为团队，如果请求的机构号为空或不存在，则返回 false，总行部门将返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/isTeam")
    @ResponseBody
    ResultObject<Boolean> isTeam(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所有的下级机构的机构号列表
     * <p>
     * 返回值不包含入参机构号
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findChildrenNodes")
    @ResponseBody
    ResultObject<List<String>> findChildrenNodes(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构所有的下级机构的机构列表
     * <p>
     * 返回值不包含入参机构号
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findChildrenNode")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findChildrenNode(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号集合查找该机构集合所有的下级机构的机构号列表
     * <p>
     * 返回值包含入参机构号集合
     *
     * @param nodeNos 机构号集合
     * @return 返回
     */
    @GetMapping("/node/findChildrenNodesByNodeNos")
    @ResponseBody
    ResultObject<List<String>> findChildrenNodesByNodeNos(@RequestParam("nodeNos") List<String> nodeNos);

    /**
     * 根据操作员所属的团队(operNode)，返回操作员权限范围内的所有营销团队信息：
     * <p>
     * 1.操作员所属团队为柜员团队，没有权限查找信息，返回空集合；
     * 2.操作员所属团队为营销团队，只能查找本团队的信息，返回本团队的信息；
     * 3.操作员所属团队为管理团队，查找其父机构本级团队和父机构下级机构的团队信息，返回所有营销团队的信息；
     * 4.操作员所属机构为总行部室(类型代码：001、002)，可以查询全行信息，返回全行的营销团队信息；
     * 5.其它机构返回空集合；
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findAllBusinessTeamsInAuth")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findAllBusinessTeamsInAuth(@RequestParam("nodeNo") String nodeNo);

    /**
     * 查找所有分行信息（一级分行，类型代码：101）
     *
     * @return 返回
     */
    @GetMapping("/node/findAllBranches")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findAllBranches();

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队信息，如果查找结果为空，则返回空集合
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findSaleTeamsByNodeNo")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> findSaleTeamsByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（公司）(机构类型：301)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findCompSaleTeamByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findCompSaleTeamByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（小微）(机构类型：302)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findSmallCompSaleTeamByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findSmallCompSaleTeamByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（零售）(机构类型：303)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/findRetailTeamByNodeNo")
    @ResponseBody
    ResultObject<NodeBaseInfoDTO> findRetailTeamByNodeNo(@RequestParam("nodeNo") String nodeNo);

    /**
     * 根据机构号查找该机构下一级机构
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @GetMapping("/node/getNextStepNodes")
    @ResponseBody
    ResultObject<List<NodeBaseInfoDTO>> getNextStepNodes(@RequestParam("nodeNo") String nodeNo);

}

