import { alertMessage } from "@/common/utils/toolJS/messageToast.js";
/**
 *
 * @param {*} options
 *        options 参数内容{
 *         url：string 请求地址
 *         method：string 请求模式，默认POST
 *         data: Object 请求参数
 *         header：Object 请求头
 *                 content-type 就下面三种
 *                 multipart/form-data
 *                 application/json 默认
 *                 application/x-www-form-urlencoded
 *         showBizError：boolean 业务错误时是否显示 alertMessage
 *        }
 * @returns
 */

export const httpRequest = (options) => {
  return new Promise((resolve, reject) => {
    tt.invokeCustomAPI({
      name: "request",
      args: {
        url: import.meta.env.VITE_SERVE + (options.url || ""),
        method: 'POST',
        header: options.header || {},
        data: {
          requestMethod: options.method.toLowerCase() || "",
          opernoKey: options.opernoKey || "",
          tokenData: {
            // customToken: "token={token}",
            customTokenKey: "Token",
            customToken: "{token}",
          },
          sendData: options.data || {},
        
        },
        showLoading: false,
      },
      success(res) {
        const str = res.result || "{}";
        try {
          const result = JSON.parse(str);
          if (import.meta.env.MODE !== "production") {
            console.log("suc请求参数：", options);
            console.log("suc回调报文：", result);
          }
          if (result.successed) {
            if (result.returnObject.success !== null && result.returnObject.success === false) {
                if (options.showBizError !== false) {
                  alertMessage(
                    `错误码[${result.returnObject.errorCode}]：${result.returnObject.message}`
                  );
                }
                reject(result.returnObject || {});
            } else{
                resolve(result.returnObject || {});
             
            }
          } else {
            alertMessage(
              result.exceptionCode
                ? `错误码[${result.exceptionCode}]：${result.exceptionMsg} ${result.exceptionMsgArgs}`
                : "系统错误"
            );
            reject("系统错误");
          }
        } catch (error) {
          alertMessage(error);
          console.log("报文不是JSON对象格式");
        }
      },
      fail(err) {
        if (import.meta.env.MODE !== "production") {
          console.log("fail请求参数：", options);
          console.log("fail回调报文：", err);
        }
        let str = "系统错误";
        if (err.errString == "timeout") str = "请求超时，请重试！";
        alertMessage(str);
        reject(err);
      },
    });
  });
};

