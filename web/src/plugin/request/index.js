import axios from "axios";
import qs from "qs";
import { ElMessage } from "element-plus";
import router from "@/router/index.js";
// 移除getActivePinia导入，不再依赖
import userStore from "@/stores/base/user";
import Cookies from 'js-cookie';
let _store = null; // 使用下划线前缀避免被格式化工具修改

const getStore = () => {
  if (!_store) {
    try {
      // 优先尝试正常获取store
      _store = userStore();
    } catch (e) {
      console.warn("Pinia未初始化，使用空操作store:", e.message);
      // 返回一个安全的空对象作为降级方案
      _store = {
        commit: () => {},
        token: "",
        state: {},
      };
    }
  }
  return _store;
};

const store = getStore();

function downloadWarn(resolve, reject, res) {
  const data = res.data;
  const fileReader = new FileReader();
  fileReader.onload = function () {
    try {
      const obj = JSON.parse(fileReader.result);
      const { success, errorCode, message } = obj || {};
      if (success === false) {
        const str = "[" + errorCode + "]:" + message;
        ElMessage.closeAll();
        ElMessage.error({
          message: str,
          customClass: "fixedIndex",
        });
        reject(obj);
      }
    } catch {
      resolve(res);
    }
  };
  fileReader.readAsText(data);
}

const service = axios.create({
  baseURL: import.meta.env.VITE_APP_BASEURL || "",
  headers: {
    "Cache-Control": "no-cache",
    "Access-Control-Allow-Origin": "*",
    "X-Requested-With": "XMLHttpRequest",
  },
  withCredentials: true,
});

service.interceptors.request.use(
  (config) => {
    config.headers = config.headers || {};
    config.headers.Token = Cookies.get('token') || "";

    const currentRoute = router.currentRoute.value;
    if (currentRoute.path === "/welcome/index") {
      config.headers.routeId = "index";
    } else if (
      config.url?.startsWith("/risk-manage") &&
      currentRoute.meta?.id
    ) {
      config.headers.routeId = currentRoute.meta.id;
    }
    return config;
  },
  (error) => Promise.reject(error),
);

// 添加响应拦截器
service.interceptors.response.use(
  function (response) {
    const { errorCode, message, success, loginResult, expInfo } = response.data;
    if (
      response.data &&
      [1000009, 1000003, "1000009", "1000003"].includes(errorCode)
    ) {
      ElMessage.closeAll();
      ElMessage.info(message || expInfo);
      //   store.commit("user/setToken", "");
      //   window.location.href = import.meta.env.VITE_APP_LOGIN_HWZ || "/login";
    } else if (success === false) {
      const str = "[" + errorCode + "]:" + message;
      ElMessage.closeAll();
      ElMessage.error({
        message: str,
        customClass: "fixedIndex",
      });
    }
    return response;
  },
  function (error) {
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
    if (process.env.NODE_ENV !== "production") {
      ElMessage.closeAll();
      ElMessage.error({
        message: msg,
        customClass: "fixedIndex",
      });
    }
    const { errorCode = "" } = (error.response || {}).data || {};
    if ([1000009, 1000003, "1000009", "1000003"].includes(errorCode)) {
      store.commit("user/setToken", "");
      window.location.href = import.meta.env.VITE_APP_LOGIN_HWZ || "/login";
    }
    return Promise.reject(error);
  },
);

function getBaseUrl(params) {
  let baseUrl = import.meta.env.VITE_APP_BASEURL || "";
  if (params.baseURL) {
    baseUrl = params.baseURL;
  } else if (params.url?.startsWith("/risk-agent")) {
    baseUrl = "";
  }
  return baseUrl;
}

export function get(params, bool) {
  // 以get提交以?和&拼接，连接到url上面
  return new Promise((resolve, reject) => {
    service({
      method: "get",
      url: params.url,
      params: params.data, // obj
      baseURL: getBaseUrl(params),
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}
export function postForm(params, bool) {
  // &连接
  return new Promise((resolve, reject) => {
    service({
      method: "post",
      url: params.url,
      data: qs.stringify(params.data), //encodeURIComponent
      params: params.params,
      baseURL: getBaseUrl(params),
      headers: {
        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
      },
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}
export function postFile(params, bool) {
  // 上传文件
  return new Promise((resolve, reject) => {
    service({
      method: "post",
      url: params.url,
      data: params.data, //new FormData formData.append
      params: params.params,
      baseURL: getBaseUrl(params),
      headers: {
        "Content-Type": "multipart/form-data;charset=UTF-8",
      },
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}
export function postJson(params, bool) {
  // json
  return new Promise((resolve, reject) => {
    service({
      method: "post",
      url: params.url,
      data: JSON.stringify(params.data), // obj
      params: params.params,
      baseURL: getBaseUrl(params),
      headers: {
        "Content-Type": "application/json;charset=UTF-8",
      },
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}

export function getFile(params, form) {
  // 下载文件
  let type = {
    "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
  };
  //form boolean  //true qs
  type = form ? type : null;
  return new Promise((resolve, reject) => {
    service({
      method: params.method || "post",
      url: params.url,
      data: form ? qs.stringify(params.data) : params.data,
      params: params.params,
      responseType: "blob",
      headers: type,
      baseURL: getBaseUrl(params),
    })
      .then((res) => {
        downloadWarn(resolve, reject, res);
      })
      .catch((err) => {
        reject(err);
      });
  });
}
export function download(params, form) {
  // 下载文件
  let type = {
    "Content-Type": "application/json",
  };
  //form boolean  //true qs
  type = form ? type : null;
  return new Promise((resolve, reject) => {
    service({
      method: params.method || "post",
      url: params.url,
      data: JSON.stringify(params.data),
      params: params.params,
      responseType: "blob",
      headers: type,
      baseURL: getBaseUrl(params),
    })
      .then((res) => {
        downloadWarn(resolve, reject, res);
      })
      .catch((err) => {
        reject(err);
      });
  });
}

export function download1(params, bool) {
  return new Promise((resolve, reject) => {
    service({
      method: params.method || "post",
      url: params.url,
      data: params.data !== undefined ? JSON.stringify(params.data) : undefined,
      params: params.params,
      baseURL: getBaseUrl(params),
      responseType: 'blob',
      headers: params.method === 'get' ? undefined : {
        'Content-Type': 'application/json;charset=UTF-8'
      }
    })
      .then(res => resolve(handleBlobResponse(res)))
      .catch(err => {
          reject(err);
      });
  });
}

/** 获取原始二进制 Blob（用于 PDF/Markdown/文本在工作区直接内联预览，不触发浏览器自动下载）。 */
export function fetchBlob(params) {
  return new Promise((resolve, reject) => {
    service({
      method: params.method || "get",
      url: params.url,
      params: params.params,
      baseURL: getBaseUrl(params),
      responseType: 'blob',
    })
      .then(res => resolve({
        blob: res.data,
        contentType: res.headers['content-type'] || 'application/octet-stream',
      }))
      .catch(err => reject(err));
  });
}
function handleBlobResponse(res) {
  const contentType = res.headers['content-type'] || 'application/octet-stream';
  const url = window.URL.createObjectURL(new Blob([res.data], { type: contentType }));
  const link = document.createElement('a');
  link.style.display = 'none';
  link.href = url;
  const contentDisposition = res.headers['content-disposition'] || '';
  const match = contentDisposition.match(/filename\*?=(?:UTF-8'')?([^;\n]+)/i);
  const rawName = match ? match[1].trim().replace(/^["']|["']$/g, '') : '舆情排查报告.pdf';
  const filename = decodeURIComponent(rawName);
  link.download = filename;
  document.body.appendChild(link);
  const e = document.createEvent('MouseEvents');
  e.initEvent('click', false, false);
  link.dispatchEvent(e);
  window.URL.revokeObjectURL(url);
  return { success: true };
}

export function deleteJson(params, bool) {
  // json
  return new Promise((resolve, reject) => {
    service({
      method: "delete",
      url: params.url,
      data: JSON.stringify(params.data), // obj
      params: params.params,
      baseURL: getBaseUrl(params),
      headers: {
        "Content-Type": "application/json;charset=UTF-8",
      },
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}

export function putJson(params, bool) {
  // json
  return new Promise((resolve, reject) => {
    service({
      method: "put",
      url: params.url,
      data: JSON.stringify(params.data), // obj
      params: params.params,
      baseURL: getBaseUrl(params),
      headers: {
        "Content-Type": "application/json;charset=UTF-8",
      },
    })
      .then((res) => {
        const {
          data: { success, result },
        } = res;
        if (bool) {
          success
            ? resolve(result === null ? undefined : result)
            : reject(res.data);
        }
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}

export function axiosApi(params, bool) {
  return new Promise((resolve, reject) => {
    service({
      ...params,
    })
      .then((res) => {
        resolve(res.data);
      })
      .catch((err) => {
        reject(err);
      });
  });
}

export function errorDetailMessage(detail, fallback) {
  if (typeof detail === 'string') {
    return detail
  }
  if (detail === undefined || detail === null) {
    return fallback
  }
  if (typeof detail === 'object' && !Array.isArray(detail)) {
    const value = detail
    if (value.code === 'cutover_blocked') {
      const mode = typeof value.mode === 'string' ? value.mode : '受保护'
      return `系统当前处于 ${mode} 模式，暂不允许创建新任务。`
    }
    if (typeof value.message === 'string') {
      return value.message
    }
  }
  try {
    return JSON.stringify(detail)
  } catch {
    return fallback
  }
}

export async function readEventStream(reader, onEvent) {
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    while (true) {
      const { value, done } = await reader.read()
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      let boundary
      while ((boundary = /\r?\n\r?\n/.exec(buffer))) {
        const frame = buffer.slice(0, boundary.index)
        buffer = buffer.slice(boundary.index + boundary[0].length)
        let type = 'message'
        const data = []
        for (const line of frame.split(/\r?\n/)) {
          if (line.startsWith('event:')) {
            type = line.slice(6).trim()
          }
          if (line.startsWith('data:')) {
            data.push(line.slice(5).trimStart())
          }
        }
        if (data.length) {
          onEvent({ type, data: JSON.parse(data.join('\n')) })
        }
      }
      if (done) {
        break
      }
    }
  } finally {
    reader.releaseLock() 
  }
}

export function mergeSignals(...signals) {
  const controller = new AbortController();
  
  const abortHandler = (reason) => {
    if (!controller.signal.aborted) {
      controller.abort(reason || new Error('Operation aborted by signal'));
    }
  };

  signals.forEach((signal) => {
    if (!signal) {
      return;
    }

    if (signal.aborted) {
      abortHandler(signal.reason);
      return;
    }

    signal.addEventListener('abort', () => abortHandler(signal.reason), { once: true });
  });

  return controller.signal;
}

export async function requestEvents(path, body, onEvent, externalSignal) {
  const baseUrl = import.meta.env.VITE_APP_BASEURL || "";
  const timeoutController = new AbortController();
  const timer = window.setTimeout(() => timeoutController.abort(), 210_000);
  const signal = externalSignal
      ? mergeSignals(externalSignal, timeoutController.signal)
      : timeoutController.signal;

  let completed;
  try {
    const response = await fetch(`${baseUrl}${path}`, {
      method: "POST",
      signal,
      headers: {
        "Content-Type": "application/json",
        Accept: "text/event-stream",
        Token : Cookies.get('token') || ""
      },
      body: JSON.stringify(body),
    });
    if (!response.ok) {
      const error = await response
        .json()
        .catch(() => ({ detail: response.statusText }));
        throw new Error(
          errorDetailMessage(error.detail, response.statusText),
          response.status,
          error.detail
        );
    }
    if (
      !response.body ||
      !response.headers.get("Content-Type")?.includes("text/event-stream")
    ) {
      throw new Error("服务未返回流式响应，请刷新页面后重试。");
      }
      await readEventStream(response.body.getReader(), (event) => {
      if (event.type === "error") {
        throw new Error(event.data.message || "回复生成失败");
      }
      if (event.type === "complete") {
        completed = event.data;
      }
      onEvent(event);
    });
    if (!completed) {
      throw new Error("回复连接已断开，正在读取已保存的消息。");
    }
    return completed;
    } catch (error) {
      if (timeoutController.signal.aborted && !externalSignal?.aborted) {
        throw new Error("回复生成超时，请查看已保存的消息。");
      }
      throw error;
    } finally {
      window.clearTimeout(timer);
    }
  }
