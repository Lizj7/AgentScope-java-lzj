/**
 * app 实例中间模块 —— 解耦 main.js 与 user.js 的循环依赖。
 * main.js 创建 app 后通过 setApp 写入，其他模块通过 getApp 同步读取。
 * 依赖链：user.js → appInstance.js（无反向引用，不构成环）
 */
let _app = null

/** main.js 创建 app 后调用，写入全局 app 引用 */
export function setApp(app) {
  _app = app
}

/** 其他模块同步获取 app 实例 */
export function getApp() {
  return _app
}
