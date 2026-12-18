import { ElMessage, ElMessageBox, ElNotification } from "element-plus";

/***************************************************************************
 * 类型判断
 * @param obj 需要判断类型的变量
 * @returns {*} 返回判断的结果
 */
function typeOf(obj) {
  const toString = Object.prototype.toString;
  const map = {
    "[object Boolean]": "boolean",
    "[object Number]": "number",
    "[object String]": "string",
    "[object Function]": "function",
    "[object Array]": "array",
    "[object Date]": "date",
    "[object RegExp]": "regExp",
    "[object Undefined]": "undefined",
    "[object Null]": "null",
    "[object Object]": "object",
  };
  return map[toString.call(obj)];
}

const HzPopup = (options) => {
  const popupType = options.popupType;
  if (popupType === "msg") {
    ElMessage(options);
  } else if (popupType === "dialog") {
    const type = options.type;
    if (type === "confirm") {
      ElMessageBox.confirm(options.message, options.title, options)
        .then((action) => {
          if (typeOf(options.confirmCallBack) === "function") {
            options.confirmCallBack(action);
          }
        })
        .catch((action) => {
          if (typeOf(options.confirmCallBack) === "function") {
            options.cancelCallBack(action);
          }
        });
    } else if (type === "errorHanlder") {
      const messageArr = options.messageArr || [];
      if (messageArr.length > 0) {
        let errorHtml = '<ul class="error-list">';
        messageArr.forEach((item) => {
          errorHtml += `<li><i class="el-icon-warning-outline"></i>${item}</li>`;
        });
        errorHtml += "</ul>";
        options.message = errorHtml;
        ElMessageBox.alert(options.message, options.title, options).catch(
          (err) => { },
        );
      }
    } else {
      ElMessageBox.confirm(options.message, options.title, options).catch(
        (err) => { },
      );
    }
  } else if (popupType === "notice") {
    ElNotification(options);
  } else if (popupType === "alert") {
    ElMessageBox.alert(options.message, options.title, options).catch(
      (err) => { },
    );
  }
};

/**
 * 默认option配置
 */
HzPopup.defaultMsgOptions = {
  message: "",
  type: "info",
  iconClass: "",
  dangerouslyUseHTMLString: false,
  customClass: "",
  duration: 2000,
  showClose: false,
  center: false,
  onClose: null,
  offset: 20,
};

/**
 * 默认option配置
 */
HzPopup.defaultDialogOptions = {
  title: "",
  message: "",
  type: "",
  showClose: true,
  lockScroll: true,
  closeOnClickModal: false,
  confirmCallBack: null,
  cancelCallBack: null,
  cancelButtonClass: "button-white",
};

HzPopup.showMsg = (options) =>
  HzPopup({
    ...HzPopup.defaultMsgOptions,
    popupType: "msg",
    type: "info",
    ...options,
  });

HzPopup.showSuccessMsg = (options) =>
  HzPopup({
    ...HzPopup.defaultMsgOptions,
    popupType: "msg",
    type: "success",
    customClass: "el-message--success",
    ...options,
  });

HzPopup.showWarnMsg = (options) =>
  HzPopup({
    ...HzPopup.defaultMsgOptions,
    popupType: "msg",
    type: "warning",
    customClass: "el-message--warning",
    ...options,
  });

HzPopup.showErrorMsg = (options) =>
  HzPopup({
    ...HzPopup.defaultMsgOptions,
    popupType: "msg",
    type: "error",
    customClass: "el-message--error",
    ...options,
  });

HzPopup.showSuccess = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "success",
    ...options,
  });

HzPopup.showWarn = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "warning",
    ...options,
  });

HzPopup.showquestion = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "info",
    ...options,
  });

HzPopup.showFail = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "error",
    ...options,
  });

HzPopup.showConfim = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "confirm",
    cancelButtonClass: "el-button--primary-plain",
    ...options,
  });

HzPopup.errorHanlder = (options) =>
  HzPopup({
    ...HzPopup.defaultDialogOptions,
    popupType: "dialog",
    type: "errorHanlder",
    showConfirmButton: false,
    showCancelButton: false,
    dangerouslyUseHTMLString: true,
    customClass: "errorHanlder",
    ...options,
  });

HzPopup.showNotice = (options) => HzPopup({ popupType: "notice", ...options });

HzPopup.showAlert = (options) => HzPopup({ popupType: "alert", ...options });

HzPopup.closeAllMsg = () => {
  ElMessage.closeAll();
};

// 移除Vue.prototype注册
// 应在main.js中使用app.config.globalProperties.HzPopup = HzPopup

export default HzPopup;
