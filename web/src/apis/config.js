"use strict";
/**
 * api方法生成配置项
 * key为方法名
 * value为请求方式(缺省为get) + " " + 请求地址
 */

// 代理关键字定义
// const proxyMock = "/mockApi";

const apiConfig = {
  loginApi: `POST /sso/V2/login`,
  // 菜单
  findByAppNoAndRoles: `/menu/findByAppNoAndRoles`,
  // 获取操作员基础信息
  getSessionId: "/login/getSessionId",
  operFlowDetail: "/heagle/loan/mod/operFlow/detail",
  // 获取操作员基础信息
  getOperBaseInfo: "/login/getOperBaseInfo",
  // 字典
  getSelectLists: "/collateral/common/sort/getInitSelect",
  // 权限控制
  findButtonsByRoles: "/menu/findButtonsByRoles",
};

export default apiConfig;
