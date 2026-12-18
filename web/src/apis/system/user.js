import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";

export function getOperByQueryApi(data) {
  const params = {
    url: '/lucene/searchOper',
    data,
  };
  return get(params);
}

export function getAppList(data) {
  const params = {
    url: '/sys/app/findAppList',
    data,
  };
  return get(params);
}

export function getUsersList(data) {
  const params = {
    url: '/sys/operInfo/findOperList',
    data,
  };
  return postJson(params);
}

export function roleFindRoleEnames(data) {
  const params = {
    url: '/sys/role/findByAppNoARoleName',
    data,
  };
  return get(params);
}

export function getOperByQuery(data) {
  const params = {
    url: '/lucene/searchOper',
    data,
  };
  return get(params);
}