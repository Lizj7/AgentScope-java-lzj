package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.hzbank.risk.newsagent.client.forest.LoginClient;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.OperEssentialInfoDTO;
import com.hzbank.risk.newsagent.dto.tripartite.login.HeagleRequestBody;
import com.hzbank.risk.newsagent.dto.tripartite.login.HeagleResponseBody;
import com.hzbank.risk.newsagent.service.common.persistent.LoginService;
import com.hzbank.risk.newsagent.service.common.persistent.NodeService;
import com.hzbank.risk.newsagent.util.ErrorMessageUtils;
import com.hzbank.micro.risk.auth.check.dto.outerface.NodeBaseInfoDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "loginService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LoginServiceImpl implements LoginService {

    private final static String SYSTEM = "管理";

    private final NodeService nodeService;

    private final OperBaseInfo operBaseInfo;

    private final LoginClient loginClient;

    @Value(value = "${app-name}")
    private String appName;

    @Value(value = "${heagle.app_no}")
    private String appNo;

    @Value(value = "${heagle.sso_url}")
    private String ssoUrl;

    @Value(value = "${heagle.cookie_path}")
    private String cookiePath;

    @Override
    public OperBaseInfoDTO getOperBaseInfo() {
        return BeanUtil.copyProperties(operBaseInfo, OperBaseInfoDTO.class);
    }

    @Override
    public String getApplicationName() {
        return appName;
    }

    @Override
    public String getOperNo() {
        return operBaseInfo.getOperNo();
    }

    @Override
    public String getOperNode() {
        return operBaseInfo.getNodeNo();
    }

    @Override
    public List<String> getAppPosCodeList() {
        return operBaseInfo.getAppPosCodeList();
    }

    @Override
    public OperEssentialInfoDTO getOperEssentialInfo() {
        OperEssentialInfoDTO operEssentialInfoDto = BeanUtil.copyProperties(operBaseInfo, OperEssentialInfoDTO.class);
        if (StrUtil.isNotBlank(operEssentialInfoDto.getNodeNo())) {
            NodeBaseInfoDTO nodeBaseInfoDto = nodeService.findFatherNode(operEssentialInfoDto.getNodeNo());
            if (Objects.nonNull(nodeBaseInfoDto)) {
                operEssentialInfoDto.setFatherNodeNo(nodeBaseInfoDto.getNodeCode());
                operEssentialInfoDto.setFatherNodeName(nodeBaseInfoDto.getNodeNameX());
            }
        }
        return operEssentialInfoDto;
    }

    @Override
    public String getSessionId(HttpServletResponse httpServletResponse) {
        Map<String, String> header = MapUtil.<String, String>builder()
                .put("Cookie", "TOKEN-PORTAL=".concat(operBaseInfo.getToken()))
                .build();
        HeagleRequestBody heagleRequestBody = HeagleRequestBody.builder().appno(appNo).token(operBaseInfo.getToken())
                .operNo(operBaseInfo.getOperNo()).build();
        Map<String, String> resultMap = ErrorMessageUtils.getResultFromJsonResponse(
                loginClient.getSessionId(ssoUrl, header, heagleRequestBody), SYSTEM
        );
        log.info("获取管理系统sessionId，返回结果：{}", JSON.toJSONString(resultMap));
        if (MapUtil.isEmpty(resultMap)) {
            return null;
        }
        HeagleResponseBody heagleResponseBody = HeagleResponseBody.builder().build();
        BeanUtil.fillBeanWithMap(resultMap, heagleResponseBody, Boolean.TRUE);
        if (Objects.isNull(heagleResponseBody) || StrUtil.isBlank(heagleResponseBody.getSessionId())) {
            return null;
        } else {
            Cookie cookie = new Cookie("JSESSIONID", heagleResponseBody.getSessionId());
            cookie.setPath(CommonConstant.FORWARD_SLASH.concat(cookiePath));
            httpServletResponse.addCookie(cookie);
            return heagleResponseBody.getSessionId();
        }
    }

}
