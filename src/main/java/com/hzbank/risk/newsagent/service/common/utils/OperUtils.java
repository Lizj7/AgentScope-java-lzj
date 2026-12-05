package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.OperService;
import com.hzbank.micro.risk.auth.check.dto.outerface.BsgSsoOperatorDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class OperUtils {

    private static OperService operService;

    private OperUtils() {
    }

    public static void setOperService(OperService operService) {
        OperUtils.operService = operService;
    }

    /**
     * 根据操作员编号获取操作员基本信息
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    public static OperBaseInfoDTO findOperByOperNo(String operNo) {
        return operService.findOperByOperNo(operNo);
    }

    /**
     * 根据操作员编号获取操作员基本信息（无缓存）
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    public static OperBaseInfoDTO findOperByOperNoNonCache(String operNo) {
        return operService.findOperByOperNoNonCache(operNo);
    }

    /**
     * 根据操作员号集合查询操作员信息
     *
     * @param operNos 操作员号集合
     * @return 返回
     */
    public static List<OperBaseInfoDTO> findOperByOperNos(List<String> operNos) {
        return operService.findOperByOperNos(operNos);
    }

    /**
     * 根据操作员编号得到操作员名称
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    public static String findOperNameByOperNo(String operNo) {
        return operService.findOperNameByOperNo(operNo);
    }

    /**
     * 查询操作员应用岗位
     *
     * @param operNo 操作员编号
     * @return 返回
     */
    public static List<String> findAppPosCodeByOperNo(String operNo) {
        return operService.findAppPosCodeByOperNo(operNo);
    }

    /**
     * 当appPosCode不为空，nodeNo为空，根据应用岗位查询操作员编号集合
     * 当appPosCode为空，nodeNo不为空，根据机构号查询操作员编号集合
     * 当appPosCode和nodeNo都不为空，根据应用岗位和机构号查询操作员编号集合
     * 当appPosCode和nodeNo都为空则返回空
     *
     * @param appPosCode 应用岗位
     * @param nodeNo     机构号
     * @return 返回
     */
    public static List<String> findOperatorNoByAppPosCode(String appPosCode, String nodeNo) {
        return operService.findOperatorNoByAppPosCode(appPosCode, nodeNo);
    }

    /**
     * 根据机构号查询机构下所有操作员
     *
     * @param nodeNo 机构号
     * @return 返回
     */
    public static List<OperBaseInfoDTO> findOperByNodeNo(String nodeNo) {
        return operService.findOperByNodeNo(nodeNo);
    }

    /**
     * 根据机构号和基础岗位查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodeNo      机构号
     * @param basePosCode 基础岗位
     * @return 返回
     */
    public static List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndBasePos(String nodeNo, String basePosCode) {
        return operService.findOperatorsByNodeNoAndBasePos(nodeNo, basePosCode);
    }

    /**
     * 根据机构号集合和基础岗位集合查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodeNoList      机构号集合
     * @param basePosCodeList 基础岗位集合
     * @return 返回
     */
    public static List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndBasePos(List<String> nodeNoList, List<String> basePosCodeList) {
        return operService.findOperatorsByNodeNoAndBasePos(nodeNoList, basePosCodeList);
    }

    /**
     * 根据机构号和应用岗位查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodeNo     机构号
     * @param appPosCode 应用岗位
     * @return 返回
     */
    public static List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndAppPos(String nodeNo, String appPosCode) {
        return operService.findOperatorsByNodeNoAndAppPos(nodeNo, appPosCode);
    }

    /**
     * 根据机构号和应用岗位查找符合要求的操作员信息，如果查询结果为空，返回null
     *
     * @param nodeNoList     机构号集合
     * @param appPosCodeList 应用岗位集合
     * @return 返回
     */
    public static List<BsgSsoOperatorDTO> findOperatorsByNodeNoAndAppPos(List<String> nodeNoList, List<String> appPosCodeList) {
        return operService.findOperatorsByNodeNoAndAppPos(nodeNoList, appPosCodeList);
    }

}
