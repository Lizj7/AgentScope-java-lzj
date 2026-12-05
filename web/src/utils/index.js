// 导出lodash中方法
export { find, findLast, chunk } from "./lodash";

export function getUrlParams() {
  // eslint-disable-next-line prefer-const
  let params = {};
  window.location.href.replace(
    /[?&]+([^=&]+)=([^&]*)/gi,
    function (m, key, value) {
      params[key] = decodeURIComponent(value);
    },
  );
  return params;
}
