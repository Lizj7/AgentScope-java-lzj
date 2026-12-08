import { mobiletype } from "@/common/utils/toolJS/mobileidentify";
import { alertMessage, showLoading, closeLoading } from "@/common/utils/toolJS/messageToast";
import { tt_common_api } from "@/common/utils/toolJS/JS_SDK_API.js";
import { showToast } from "vant";
import router from "../router/index";
const removeSpacesAndEmptyLines = (text) => {
  // 使用正则表达式去除所有空格符号，包括空格、制表符、换页符等
  const removeSpacesRegex = /[\s]+/g;
  // 使用正则表达式去除所有空行，定义为由一个或多个换行符组成的行
  const removeEmptyLinesRegex = /^(?=\n)$|^\s*(\r\n|\r|\n)\s*$/g;
  // 先去除所有空格
  // let result = text.replace(removeSpacesRegex, "");
  // 再去除所有空行
  let result = text.replace(removeEmptyLinesRegex, "");
  return result;
};
import { nextTick } from "vue";

export const commonImageDownLoadUrl = (url) => {
  // base64 图片直接透传，不经过下载地址转换
  if (url && typeof url === "string" && url.startsWith("data:image")) {
    return url;
  }
  const baseMain = location.origin;
  return `${baseMain}/FsHarmony/download/hyl/v2`;
  // return `${baseMain}/FsHarmony/download/hyl/v2?downloadoperno=${userInfo.value.operNo}&downloadtoken=${userToken.value}&fileUrl=${url}`;
};

// 截取字符串中的对象
export const extractJsonFromString = (text = "") => {
  if (!text) return {};
  const match = text.match(/{[\s\S]*}/);
  if (match) {
    const jsonObj = JSON.parse(match[0]);
    return jsonObj;
  }
};
export const pxTovw = (px, unit = "vw") => {
  return px / 7.5 + unit;
};
export const isIOS = () => (mobiletype() == 2 ? true : false);
export const isHarmony = () => (mobiletype() == 4 ? true : false);
export const isMobile = () => {
  const isTouchDevice = navigator.maxTouchPoints > 0;
  const isMobileUA = /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent);
  return isMobileUA || isTouchDevice;
};
export const scrollToBottom = (el, obj) => {
  nextTick(() => {
    if (el) {
      // 延时间安卓滚动闪动问题
      setTimeout(() => {
        // behavior: "smooth"
        el.scrollTo({ top: el.scrollHeight, ...obj });
      }, 100);
    }
  });
};
export const copyText = (text = "") => {
  if (text.length == 0) {
    alertMessage("复制文本不能为空");
    return;
  }
  let name = "";
  let args = {};
  if (getOSInfo().isOpenHarmony) {
    name = "addClipboard";
    args.data = removeSpacesAndEmptyLines(text);
  } else {
    name = "copyToPasteboard";
    args.text = removeSpacesAndEmptyLines(text);
  }
  tt.invokeCustomAPI({
    name: getOSInfo().isOpenHarmony ? "addClipboard" : "copyToPasteboard",
    args,
    success(res) {
      alertMessage("复制成功");
    },
    fail(res) {
      alertMessage("复制失败");
    },
  });
};

export const debounce = (func, wait = 0) => {
  let timeout = null;
  return function () {
    const context = this;
    const args = arguments;
    clearTimeout(timeout);
    timeout = setTimeout(() => {
      func.apply(context, args); // 延迟执行函数
    }, wait);
  };
};

export const generateUUID = () => {
  return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, function (c) {
    var r = (Math.random() * 16) | 0,
      v = c === "x" ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
};

// 当前时间
export const getCurrentTime = () => {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0"); // 月份从0开始，需要加1并填充为两位数
  const day = String(now.getDate()).padStart(2, "0"); // 填充为两位数
  const hours = String(now.getHours()).padStart(2, "0"); // 填充为两位数
  const minutes = String(now.getMinutes()).padStart(2, "0"); // 填充为两位数
  const seconds = String(now.getSeconds()).padStart(2, "0"); // 填充为两位数
  const formattedDate = `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`;
  return {
    yyyy_mm_dd: formattedDate.split(" ")[0],
    hh_mm_ss: formattedDate.split(" ")[1],
    year,
    month,
    day,
    hours,
    minutes,
    seconds,
  };
};
export const formatNumberWithCommas = (x) => {
  if (!x) return "";
  return new Intl.NumberFormat().format(x);
};
// 获取指定地址中的参数
export const getSearchUrlParams = (urlStr = "") => {
  if (!urlStr) return {};
  // 创建一个 URL 对象
  const url = new URL(urlStr);
  // 使用 URLSearchParams 解析查询参数
  const params = new URLSearchParams(url.search);
  // 获取所有参数
  const allParams = Object.fromEntries(params.entries());
  return allParams;
};

// 获取指定地址中的参数
export const getHashUrlParams = () => {
  const params = new URLSearchParams(window.location.hash.split("?")[1] || "");
  const paramsObject = Object.fromEntries(params.entries());
  return paramsObject;
};

export const chooseImageBase64Fun = async (params = {}) => {
  const new_params = {
    sourceType: ["camera", "album"],
    compressed: true,
    waterMarker: false,
    base64: true,
    count: 1,
    ...params,
  };
  console.log("chooseImageBase64Fun", new_params);
  // base64 魔数 -> MIME 类型，未命中兜底 png
  const BASE64_MIME_MAP = [
    { prefix: "/9j/", mime: "image/jpeg" },
    { prefix: "iVBORw0K", mime: "image/png" },
    { prefix: "/R0IGODIh/", mime: "image/gif" },
    { prefix: "/UkIGR/", mime: "image/webp" },
  ];
  const getBase64Mime = (str = "") => BASE64_MIME_MAP.find(({ prefix }) => str.startsWith(prefix))?.mime || "image/png";
  const { result } = await tt_common_api("chooseImageBase64", new_params);
  const flatList = Array.isArray(result) ? result.flat(Infinity) : [];
  console.log("result", getBase64Mime(flatList[0]));
  return flatList.filter(Boolean).map((str) => `data:${getBase64Mime(str)};base64,${str}`);
};

export const getOSInfo = () => {
  const ua = navigator.userAgent;
  return {
    isOpenHarmony:
      /OpenHarmony|HarmonyOS/i.test(ua) || typeof ohos !== "undefined" || typeof requireNative !== "undefined",
    isHarmonyOS: /HarmonyOS/i.test(ua),
    isAndroid: /Android/i.test(ua),
    isIOS: /iPhone|iPad|iPod/i.test(ua),
  };
};

// 检测div是否在滚动
export const divElementIsScrolling = (divElement) => {
  if (!divElement) return;
  return new Promise((resolve) => {
    const observer = new IntersectionObserver(
      (entries) => {
        console.log("entries", entries[0]);

        resolve(entries[0].isIntersecting);
      },
      {
        root: divElement,
        threshold: [0, 1],
      }
    );
    observer.observe(divElement);
  });
};

// 对象转 searchParams
export const objectSearchParams = (params = {}) => {
  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    searchParams.append(key, value);
  });
  const queryString = "?" + searchParams.toString();
  return queryString;
};

/**
 * 回退的公共方法
 */
export const manpowerResourceBack = () => {
  try {
    if (window.history.state.back) {
      router.back();
      return;
    }
    if (navigator.userAgent.indexOf("Feishu") > -1) {
      tt.closeWindow({
        fail: () => {},
      });
      return;
    }
    tt_common_api("closePage", { closeType: 3 });
  } catch (error) {
    showToast({ message: error });
  }
};

export const isPlainObject = (data) => {
  return Object.prototype.toString.call(data) === "[object Object]";
};

export const downloadImage = (url, callBack = () => {}) => {
  if (!url) return;
  showLoading("下载中...");
  tt.invokeCustomAPI({
    name: "download",
    args: {
      url,
      hiddenLoading: true,
      fileName: new Date().getTime() + ".png", //没有则不传
    },
    success: (res) => {
      alertMessage("下载成功");
      console.log("[res]", res);
      closeLoading();
      callBack(true);
    },
    fail: (err) => {
      console.log("[err]", err);
      closeLoading();
      alertMessage("下载失败");
      callBack(false);
    },
  });
};

export const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

// 过滤内容中的代码块标识（防止wf拦截）
export const deleteTextCode = (str) => {
  return str.replace(/```[\s\S]*?```/g, "");
};

// 创建元素选择文件
/**
 * type:file|image 选择文件类型
 * multiple:true, 多选
 *
 */
export const createFileSelect = (type = "file", multiple = false, capture = false) => {
  return new Promise((resolve, reject) => {
    const fileInput = document.createElement("input");
    const acceptFile = [
      "application/msword",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      "application/vnd.ms-excel",
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      "application/vnd.ms-powerpoint",
      "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    ].join(",");
    const acceptImage = "image/*";
    fileInput.type = "file";
    fileInput.multiple = multiple;
    fileInput.accept = type === "file" ? acceptFile : acceptImage;
    if (capture) {
      fileInput.capture = "environment";
    }
    fileInput.onchange = handleImageSelect;
    fileInput.click();
    function handleImageSelect(event) {
      event.preventDefault();
      fileInput.remove();
      const files = Array.from(event.target.files);
      if (files) {
        resolve(files);
      } else {
        reject();
      }
    }
  });
};

