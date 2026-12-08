import { tt_common_api } from "@/common/utils/toolJS/JS_SDK_API";
// import {
//   commonUploadImagesApi,
//   commonAgentClawUploadImagesApi,
// } from "@/pages/FS_AILargeModel/Api/index";
import { chooseImageBase64Fun } from "../../utils/tools";

// 选择图片（base64）
export const chooseBase64ImageFun = async (params) => await chooseImageBase64Fun(params);

const getExtByMime = (mime = "") => {
  const extMap = {
    "image/png": "png",
    "image/jpeg": "jpg",
    "image/jpg": "jpg",
    "image/webp": "webp",
    "image/gif": "gif",
    "application/pdf": "pdf",
  };
  return extMap[mime] || "";
};

export const base64ToFile = (base64String = "") => {
  if (!base64String) return;
  const arr = base64String.split(",");
  const mime = arr[0].match(/:(.*?);/)[1];
  const bstr = atob(arr[1]);
  let n = bstr.length;
  const u8arr = new Uint8Array(n);
  while (n--) {
    u8arr[n] = bstr.charCodeAt(n);
  }
  // 创建Blob对象
  const blob = new Blob([u8arr], { type: mime });
  console.log("blob", blob.type);
  // 创建File对象
  return new File([blob], `${Date.now()}.${getExtByMime(blob?.type) || "png"}`, { type: mime });
};

// base64 转文件上传
export const base64ToFileUploadFun = async (base64Url = "") => {
  return new Promise(async (resolve, reject) => {
    // if (!base64Url) return reject();
    // const file = base64ToFile(base64Url, `${new Date().getTime()}.png`);
    // const { success, dataList } = await commonUploadImagesApi([file]);
    // if (!success) return reject();
    // resolve(dataList);
    resolve();
  });
};

// agentClaw 模式问答 base转文件上传
export const agentClawFileUploadFun = async (files = []) => {
  return new Promise(async (resolve, reject) => {
    // if (!Array.isArray(files)) return reject();
    // const { success, dataList } = await commonAgentClawUploadImagesApi(files);
    // if (!success) return reject(null);
    // resolve(dataList);
    resolve();
  });
};

// 图片上传
export const chooseLocalImageUploadFun = async ({
  params = { sourceType: ["album"], count: 1 },
  beforeRead = () => {}, // 上传前
  afterRead = () => {}, // 上传后
  uploadFail = () => {}, // 上传失败
}) => {
  const chooseImageParams = {
    sourceType: ["camera", "album"],
    compressed: true,
    waterMarker: false,
    base64: true,
    count: params.count,
    ...params,
  };

  const result = await chooseImageBase64Fun(chooseImageParams);
  if (Array.isArray(result)) {
    const base64UrlList = [];
    const files = [];
    result.forEach((str) => {
      base64UrlList.push(str);
      const file = base64ToFile(str);
      files.push(file);
    });
    if (files.length == 0) return;
    beforeRead(base64UrlList);
    try {
      const resdataList = [];
      for (const file of files) {
        const { success, dataList } = await commonUploadImagesApi([file]);
        if (success && dataList.length > 0) {
          resdataList.push(...dataList);
        } else {
          uploadFail();
          return;
        }
      }
      if (resdataList.length === files.length) {
        afterRead(resdataList);
      }
    } catch (error) {
      uploadFail();
    }
  }
};
