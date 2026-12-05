package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.LuceneDTO;

import java.util.List;

import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OrgnzationTreeDTO;


/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface LuceneService {

    /**
     * 模糊匹配操作员信息
     *
     * @param keyword 操作员信息关键字
     * @param nodeNo  限定机构，只在当前机构的所有子机构和本机构范围内查询
     * @return 返回
     */
    LuceneDTO searchOper(String keyword, String nodeNo);

    /**
     * 模糊匹配客户信息
     *
     * @param keyword  客户信息关键字
     * @param custType 默认不传匹配全部客户，也可限定客户类型（00-对私，01-对公）
     * @return 返回
     */
    LuceneDTO searchCust(String keyword, String custType);

    /**
     * 模糊匹配机构信息
     *
     * @param orgnzationTreeDto 机构查询参数
     * @return 返回
     */
    LuceneDTO searchNode(OrgnzationTreeDTO orgnzationTreeDto);

    /**
     * 模糊匹配应用岗位信息
     *
     * @param keyword 应用岗位信息关键字
     * @return 返回
     */
    LuceneDTO searchPost(String keyword);

    /**
     * 模糊匹配产品信息
     *
     * @param keyword 产品信息关键字
     * @return 返回
     */
    LuceneDTO searchProduct(String keyword);

    /**
     * 模糊匹配核算网点信息
     *
     * @param keyword 核算网点信息关键字
     * @return 返回
     */
    LuceneDTO searchNodeArea(String keyword);

    /**
     * 模糊匹配授信投资产品信息
     *
     * @param keyword 授信投资产品信息关键字
     * @return 返回
     */
    LuceneDTO searchCreditProduct(String keyword);

    /**
     * 模糊匹配集团信息
     *
     * @param keyword       关键字
     * @param custCycleType 集团与关联类型 1：集团，2：关联圈
     * @return 返回
     */
    LuceneDTO searchGroup(String keyword, String custCycleType);

    /**
     * 模糊匹配菜单信息
     *
     * @param keyword 菜单匹配信息
     * @return 返回
     */
    LuceneDTO searchMenu(String keyword);

    /**
     * 模糊匹配操作员信息
     *
     * @param keyword 操作员信息关键字
     * @param nodeNo  限定机构，只在当前机构的所有子机构和本机构范围内查询
     * @return 返回
     */
    List<OperBaseInfoDTO> searchOperList(String keyword, String nodeNo);

}
