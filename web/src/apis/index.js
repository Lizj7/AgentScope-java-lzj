"use strict";

/**
 * 根据config.js中配置项生成api方法并导出
 * 实际使用中可结合自身需求进一步加工
 */
import QS from "qs";
import apiConfig from "./config";
import HttpClient from "./HttpClient";
// eslint-disable-next-line prefer-const
let Apis = {};
// eslint-disable-next-line prefer-const
for (let key in apiConfig) {
  let method = "GET",
    url = "";
  const currValue = apiConfig[key];
  // 解析请求方式和请求地址
  const [confMethod, confUrl] = currValue.split(" ");
  method = confUrl ? confMethod : "GET";
  url = confUrl ? confUrl : confMethod;
  // eslint-disable-next-line prefer-const
  let requestData = {
    method,
    url,
  };

  Apis[key] = (data) => {
    // 暂处理get和post请求 可自行拓展
    if (method === "POST") {
      requestData.data = JSON.stringify(data);
    } else if (method === "GET") {
      requestData.params = QS.parse(data);
    }
    return new Promise((resolve, reject) => {
      HttpClient.instance(requestData)
        .then((res) => {
          const {
            data: { success, result },
          } = res;
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        })
        .catch((error) => {
          reject(error);
        });
    });
  };
}

export default Apis;
