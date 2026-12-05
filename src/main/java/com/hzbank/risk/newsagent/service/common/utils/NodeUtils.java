package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.NodeService;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class NodeUtils {

    private static NodeService nodeService;

    private NodeUtils() {
    }

    public static void setNodeService(NodeService nodeService) {
        NodeUtils.nodeService = nodeService;
    }

    /**
     * 根据机构号获取机构基本信息
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findNodeByNodeNo(String nodeNo) {
        return nodeService.findNodeByNodeNo(nodeNo);
    }

    /**
     * 根据机构号获取机构名称
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static String findNodeNameByNodeNo(String nodeNo) {
        return nodeService.findNodeNameByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构所属的一级分行信息，如果该机构本身是一级分行，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的一级分行，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findFirstBankByNodeNo(String nodeNo) {
        return nodeService.findFirstBankByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构所属的辖区信息，如果该机构本身是辖区，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的辖区，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findFirstBankAreaByNodeNo(String nodeNo) {
        return nodeService.findFirstBankAreaByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构所属的直销机构信息，如果该机构本身是直销机构，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的直销机构，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findDirectSaleByNodeNo(String nodeNo) {
        return nodeService.findDirectSaleByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构所属的总行一级部室信息，如果该机构本身是总行一级部室，则返回其本身的信息，
     * 如果传入的机构号不存在或者找不到该机构所属的总行一级部室，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findHeadFirstLevelNodeNo(String nodeNo) {
        return nodeService.findHeadFirstLevelNodeNo(nodeNo);
    }

    /**
     * 获取机构对应的上级机构（总行一级部室、一级分行、辖区、直销机构）的机构信息，不存在返回 null
     * 非总行部室和杭州地区时，默认一级分行优先
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findSuperiorOrgan(String nodeNo) {
        return nodeService.findSuperiorOrgan(nodeNo);
    }

    /**
     * 获取机构对应的上级机构（总行一级部室、一级分行、辖区、直销机构）的机构信息，不存在返回 null
     *
     * @param nodeNo   机构号
     * @param priority 非总行部室和杭州地区时，获取机构的优先度（0：一级分行优先，1：辖区或直销机构优先）
     * @return 返回
     */
    public static NodeBaseInfoDTO findSuperiorOrgan(String nodeNo, String priority) {
        return nodeService.findSuperiorOrgan(nodeNo, priority);
    }

    /**
     * 获取机构对应的一级分行或辖区或直销机构的机构号，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    public static NodeBaseInfoDTO findFirstBankOrFirstBankAreaByNodeNo(String nodeNo) {
        return nodeService.findFirstBankOrFirstBankAreaByNodeNo(nodeNo);
    }

    /**
     * 获取机构对应的辖区或一级分行或直销机构的机构号，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    public static NodeBaseInfoDTO findBankAreaOrFirstBankByNodeNo(String nodeNo) {
        return nodeService.findBankAreaOrFirstBankByNodeNo(nodeNo);
    }

    /**
     * 取机构对应的总行一级部室或一级分行或辖区或直销机构的机构号，不存在返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    @Deprecated
    public static String findFirstBankOrJurisdictionByNodeNo(String nodeNo) {
        return nodeService.findFirstBankOrJurisdictionByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构直接下属的团队信息，如果查找结果为空则返回空集合，
     * 如果查找机构为总行（00000000）或总行部室（01000000），则返回总行一级部室和总行二级部室
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findChildTeamsByNodeNo(String nodeNo) {
        return nodeService.findChildTeamsByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构的父机构信息，如果该机构或父机构不存在，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findFatherNode(String nodeNo) {
        return nodeService.findFatherNode(nodeNo);
    }

    /**
     * 根据机构号查找该机构的上级分行(机构类型代码：101)信息，如果查找结果为空，返回 null
     * 当请求的机构号本身为分行时，返回本身
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findBranchByNodeNo(String nodeNo) {
        return nodeService.findBranchByNodeNo(nodeNo);
    }

    /**
     * 据机构号查找该机构的上级支行(机构类型代码：121)信息，如果查找结果为空，返回 null
     * 当请求的机构号本身为辖属支行时，返回本身
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findFatherSubbranchByNodeNo(String nodeNo) {
        return nodeService.findFatherSubbranchByNodeNo(nodeNo);
    }

    /**
     * 根据机构类型获取对应的类型名称，如果查找结果为空，返回 null
     *
     * @param nodeType 机构类型
     * @return 返回
     */
    public static String findNodeTypeName(String nodeType) {
        return nodeService.findNodeTypeName(nodeType);
    }

    /**
     * 据机构号查找该机构的下级支行(机构类型代码：121)信息，如果查找结果为空，返回空的列表，
     * 当请求的机构号本身为支行时，返回结果会包含该支行
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findSubbranchByNodeNo(String nodeNo) {
        return nodeService.findSubbranchByNodeNo(nodeNo);
    }

    /**
     * 判断childNo(下级)和fatherNo(上级)是否存在层级关系，检查的层级向上追溯到分行(机构类型：101)
     * 1.如果存在层级关系，返回 true，否则返回 false
     * 2.当层级向上追溯到分行(机构类型：101)，childNo 和 fatherNo 依然不存在层级关系时，返回 false
     *
     * @param childNo  下级机构
     * @param fatherNo 上级机构
     * @return 返回
     */
    public static Boolean isParentRelation(String childNo, String fatherNo) {
        return nodeService.isParentRelation(childNo, fatherNo);
    }

    /**
     * 判断机构号是否属于总行，如果请求的机构属于总行，返回 true，否则返回 false
     * 1.机构类型代码：000、001、002
     * 2.总行票据池业务中心和总行部室_投资银行部_投融发展部的所有子机构
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isNodeOfHeadOffice(String nodeNo) {
        return nodeService.isNodeOfHeadOffice(nodeNo);
    }

    /**
     * 判断机构是否是分行(机构代码：101), 如果请求的机构是分行，返回 true
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isBranch(String nodeNo) {
        return nodeService.isBranch(nodeNo);
    }

    /**
     * 判断机构是否是支行(机构代码：121), 如果请求的机构是支行，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isSubbranch(String nodeNo) {
        return nodeService.isSubbranch(nodeNo);
    }

    /**
     * 判断机构是否是辖区(机构代码：111), 如果请求的机构是辖区，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isAreaBank(String nodeNo) {
        return nodeService.isAreaBank(nodeNo);
    }

    /**
     * 判断机构是否是直销机构(机构代码：400), 如果请求的机构是直销机构，返回 true，否则返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isDirectSale(String nodeNo) {
        return nodeService.isDirectSale(nodeNo);
    }

    /**
     * 判断机构是否为团队，如果请求的机构号为空或不存在，则返回 false，总行部门将返回 false
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static Boolean isTeam(String nodeNo) {
        return nodeService.isTeam(nodeNo);
    }

    /**
     * 根据机构号查找该机构所有的下级机构的机构号列表
     * <p>
     * 返回值不包含入参机构号
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<String> findChildrenNodes(String nodeNo) {
        return nodeService.findChildrenNodes(nodeNo);
    }

    /**
     * 根据机构号查找该机构所有的下级机构的机构号列表
     * <p>
     * 返回值不包含入参机构号
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findChildrenNode(String nodeNo) {
        return nodeService.findChildrenNode(nodeNo);
    }

    /**
     * 根据机构号集合查找该机构集合所有的下级机构的机构号列表
     * <p>
     * 返回值包含入参机构号集合
     *
     * @param nodeNos 机构号集合
     * @return 返回
     */
    public static List<String> findChildrenNodesByNodeNos(List<String> nodeNos) {
        return nodeService.findChildrenNodesByNodeNos(nodeNos);
    }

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
    public static List<NodeBaseInfoDTO> findAllBusinessTeamsInAuth(String nodeNo) {
        return nodeService.findAllBusinessTeamsInAuth(nodeNo);
    }

    /**
     * 查找所有分行信息（一级分行，类型代码：101）
     *
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findAllBranches() {
        return nodeService.findAllBranches();
    }

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队信息，如果查找结果为空，则返回空集合
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> findSaleTeamsByNodeNo(String nodeNo) {
        return nodeService.findSaleTeamsByNodeNo(nodeNo);
    }

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（公司）(机构类型：301)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findCompSaleTeamByNodeNo(String nodeNo) {
        return nodeService.findCompSaleTeamByNodeNo(nodeNo);
    }

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（小微）(机构类型：302)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findSmallCompSaleTeamByNodeNo(String nodeNo) {
        return nodeService.findSmallCompSaleTeamByNodeNo(nodeNo);
    }

    /**
     * 根据机构号(分行、支行、营销本级（分行）)查找营销团队（零售）(机构类型：303)信息，如果查找结果为空，则返回 null
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static NodeBaseInfoDTO findRetailTeamByNodeNo(String nodeNo) {
        return nodeService.findRetailTeamByNodeNo(nodeNo);
    }

    /**
     * 根据机构号查找该机构下一级机构
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<NodeBaseInfoDTO> getNextStepNodes(String nodeNo) {
        return nodeService.getNextStepNodes(nodeNo);
    }

}

