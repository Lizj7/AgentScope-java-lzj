"use strict";
/**
 * axios简单封装
 * 可自行拓展
 */
import Axios from "axios";
import { ElMessage } from "element-plus";

// 异步获取 store
let storeInstance = null;
const getStore = async () => {
  if (!storeInstance) {
    const useUserStore = await import("@/stores/base/user");
    storeInstance = useUserStore.default();
  }
  return storeInstance;
};

class Client {
  instance = null;
  options = {};
  constructor(options = {}) {
    this.instance = {};
    this.options = {
      headers: {
        "Cache-Control": "no-cache",
        "Content-Type": "application/json;charset=UTF-8",
      },
      ...options,
    };
    this._init();
  }
  _init() {
    this.instance = Axios.create(this.options);
  }
  /**
   * @method 设置请求头
   * @param { Json Object } config {key: "Auth", value: "ddkjjk"}
   */
  setHeader(config = {}) {
    const { key, value } = config;
    if (!key || !value) {
      return "传参错误!";
    }
    this.instance.defaults.headers.common[key] = value;
  }
  /**
   * 请求拦截器配置
   * 参数与axios request.use保持一致
   */
  requestUse(...args) {
    return this.instance.interceptors.request.use(...args);
  }
  /**
   * 响应拦截器
   * 参数与axios response.use保持一致
   */
  responseUse(...args) {
    return this.instance.interceptors.response.use(...args);
  }
  /**
   * 设置baseurl
   */
  setBaseUrl(baseURL = import.meta.env.VITE_APP_BASEURL) {
    this.instance.defaults.baseURL = baseURL;
  }
}

const HttpClient = new Client();

HttpClient.setBaseUrl();
HttpClient.setHeader({ key: "withCredentials", value: true });
HttpClient.setHeader({ key: "Access-Control-Allow-Origin", value: "*" });
HttpClient.setHeader({ key: "X-Requested-With", value: "XMLHttpRequest" });
// 具体请求拦截器配置
HttpClient.requestUse((config) => {
  config.headers["Token"] = localStorage.getItem("token");
  return config;
});

// 具体响应拦截器配置
HttpClient.responseUse(
  async (response) => {
    const userStore = await getStore();
    const { errorCode, message, success, loginResult, expInfo } = response.data;
    if (
      response.data &&
      [1000009, 1000003, "1000009", "1000003"].includes(errorCode)
    ) {
      ElMessage.closeAll();
      ElMessage.info(message || expInfo);
      userStore.setToken("");
      window.location.href = import.meta.env.VITE_APP_LOGIN_HWZ;
    } else if (success === false) {
      const str = "[" + errorCode + "]:" + message;
      ElMessage.closeAll();
      ElMessage.error(str);
    }
    return response;
  },
  (error) => {
    let msg = "连接错误";
    if (error && error.response) {
      switch (error.response.status) {
        case 400:
          msg = "错误请求";
          break;
        case 401:
          msg = "未授权，请重新登录";
          break;
        case 403:
          msg = "拒绝访问";
          break;
        case 404:
          msg = "请求错误,未找到该资源";
          break;
        case 405:
          msg = "请求方法未允许";
          break;
        case 408:
          msg = "请求超时";
          break;
        case 500:
          msg = "服务器端出错";
          break;
        case 501:
          msg = "网络未实现";
          break;
        case 502:
          msg = "网络错误";
          break;
        case 503:
          msg = "服务不可用";
          break;
        case 504:
          msg = "网络超时";
          break;
        case 505:
          msg = "http版本不支持该请求";
          break;
        default:
          msg = `连接错误${error.response.status}`;
      }
    } else {
      msg = "连接服务器失败!";
    }
    ElMessage.error(msg);
    return Promise.reject(error);
  },
);

export default HttpClient;
