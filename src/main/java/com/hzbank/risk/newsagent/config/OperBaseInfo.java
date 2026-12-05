package com.hzbank.risk.newsagent.config;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
// [LOCAL-DEV] 本地无行内 auth-check-dto 与 OperUtils 远程调用，暂注释，回内网恢复
// import com.hzbank.risk.newsagent.service.common.utils.OperUtils;
// import com.hzbank.micro.risk.auth.check.dto.outerface.OperBaseInfoDTO;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.List;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Component
@RequestScope
@SuppressWarnings("unused")
public class OperBaseInfo {

    /**
     * 操作员编号
     */
    @Getter
    @Setter
    private String operNo;

    /**
     * 操作员名称
     */
    @Setter
    private String operName;

    /**
     * 机构编号
     */
    @Setter
    private String nodeNo;

    /**
     * 机构名称
     */
    @Setter
    private String nodeName;

    /**
     * 网点编号
     */
    @Setter
    private String areaCode;

    /**
     * 员工号
     */
    @Setter
    private String emplNo;

    /**
     * 应用岗位编码
     */
    private List<String> appPosCodeList;

    /**
     * 基础岗位编码
     */
    private List<String> basePosCodeList;

    /**
     * token
     */
    @Getter
    @Setter
    private String token;

    private void getOperBaseInfo(String operNo) {
        // [LOCAL-DEV] 本地模式不调用行内远程 OperUtils，使用请求上下文注入的默认操作员信息
        // setValue(OperUtils.findOperByOperNo(operNo));
    }

    private void getOperBaseInfoNonCache(String operNo) {
        // [LOCAL-DEV] 本地模式不调用行内远程 OperUtils
        // setValue(OperUtils.findOperByOperNoNonCache(operNo));
    }

    /* [LOCAL-DEV] 回内网恢复 OperBaseInfoDTO 映射
    private void setValue(OperBaseInfoDTO operBaseInfoDto) {
        if (Objects.nonNull(operBaseInfoDto)) {
            this.operName = operBaseInfoDto.getOperName();
            this.nodeNo = operBaseInfoDto.getNodeNo();
            this.nodeName = operBaseInfoDto.getNodeName();
            this.areaCode = operBaseInfoDto.getAreaCode();
            this.emplNo = operBaseInfoDto.getEmplNo();
            this.appPosCodeList = operBaseInfoDto.getAppPosCodeList();
            this.basePosCodeList = operBaseInfoDto.getBasePosCodeList();
        }
    }
    */

    public String getOperName() {
        if (StrUtil.isBlank(this.operName)) {
            getOperBaseInfo(this.operNo);
        }
        if (StrUtil.isBlank(this.operName)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到operName，operNo：{}，operName：{}", this.operNo, this.operName);
        }
        return this.operName;
    }

    public String getNodeNo() {
        if (StrUtil.isBlank(this.nodeNo)) {
            getOperBaseInfo(this.operNo);
        }
        if (StrUtil.isBlank(this.nodeNo)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到nodeNo，operNo：{}，nodeNo：{}", this.operNo, this.nodeNo);
        }
        return this.nodeNo;
    }

    public String getNodeName() {
        if (StrUtil.isBlank(this.nodeName)) {
            getOperBaseInfo(this.operNo);
        }
        if (StrUtil.isBlank(this.nodeName)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到nodeName，operNo：{}，nodeName：{}", this.operNo, this.nodeName);
        }
        return this.nodeName;
    }

    public String getAreaCode() {
        if (StrUtil.isBlank(this.areaCode)) {
            getOperBaseInfo(this.operNo);
        }
        if (StrUtil.isBlank(this.areaCode)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到areaCode，operNo：{}，areaCode：{}", this.operNo, this.areaCode);
        }
        return areaCode;
    }

    public String getEmplNo() {
        if (StrUtil.isBlank(this.emplNo)) {
            getOperBaseInfo(this.operNo);
        }
        if (StrUtil.isBlank(this.emplNo)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到emplNo，operNo：{}，emplNo：{}", this.operNo, this.emplNo);
        }
        return this.emplNo;
    }

    public List<String> getAppPosCodeList() {
        if (CollUtil.isEmpty(this.appPosCodeList)) {
            getOperBaseInfo(this.operNo);
        }
        if (CollUtil.isEmpty(this.appPosCodeList)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到appPosCodeList，operNo：{}，appPosCodeList：{}", this.operNo,
                    JSON.toJSONString(this.appPosCodeList));
        }
        return CollUtil.isEmpty(this.appPosCodeList) ? CollUtil.newArrayList() : this.appPosCodeList;
    }

    public List<String> getBasePosCodeList() {
        if (CollUtil.isEmpty(this.basePosCodeList)) {
            getOperBaseInfo(this.operNo);
        }
        if (CollUtil.isEmpty(this.basePosCodeList)) {
            getOperBaseInfoNonCache(operNo);
            log.error("通过缓存接口未获取到basePosCodeList，operNo：{}，basePosCodeList：{}", this.operNo,
                    JSON.toJSONString(this.basePosCodeList));
        }
        return CollUtil.isEmpty(this.basePosCodeList) ? CollUtil.newArrayList() : this.basePosCodeList;
    }

}