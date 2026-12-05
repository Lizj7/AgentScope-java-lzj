import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";
export function findRoleList(data) {
  const params = {
    url: "/sys/role/findRoleList",
    data,
    baseURL:'/micro-risk-auth-check'
  };
  return postJson(params, true);
}