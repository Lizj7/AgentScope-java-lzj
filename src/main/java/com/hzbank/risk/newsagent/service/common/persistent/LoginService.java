package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.OperEssentialInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public interface LoginService {

    /**
     * 获取操作员基本信息
     *
     * @return 返回
     */
    OperBaseInfoDTO getOperBaseInfo();

    /**
     * 获取系统名称
     *
     * @return 返回
     */
    String getApplicationName();

    /**
     * 获取操作员号
     *
     * @return 返回
     */
    String getOperNo();

    /**
     * 获取操作员所属机构
     *
     * @return 返回
     */
    String getOperNode();

    /**
     * 获取操作员应用岗位
     *
     * @return 返回
     */
    List<String> getAppPosCodeList();

    /**
     * 获取操作员基本信息（增加父级机构信息）
     *
     * @return 返回
     */
    OperEssentialInfoDTO getOperEssentialInfo();

    /**
     * 获取管理系统sessionId
     *
     * @param httpServletResponse httpServletResponse
     * @return 返回
     */
    String getSessionId(HttpServletResponse httpServletResponse);

}
