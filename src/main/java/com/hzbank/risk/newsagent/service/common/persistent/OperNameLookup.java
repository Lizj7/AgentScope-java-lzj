package com.hzbank.risk.newsagent.service.common.persistent;

/** 操作员姓名查询契约。内网由 OperService 实现，本地构建无需依赖内网 DTO。 */
@FunctionalInterface
public interface OperNameLookup {

    /** 按操作员工号查询姓名，未查到时可返回空值。 */
    String findOperNameByOperNo(String operNo);
}
