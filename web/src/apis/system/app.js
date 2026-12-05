import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";


export function buryPoint(data) {
  const params = {
    url: '/sys/favorite/addOperFavorite',
    data,
  };
  return postJson(params);
}

export function delMicroService(data) {
  const params = {
    url: '/sys/app/updateValid',
    data,
  };
  return get(params);
}

export function findAppListPage(data) {
  const params = {
    url: '/sys/app/findAppListPage',
    data,
  };
  return postJson(params);
}

export function updateAppCoperate(data) {
  const params = {
    url: '/sys/app/updateApp',
    data,
  };
  return postJson(params);
}

export function addAppCoperate(data) {
  const params = {
    url: '/sys/app/addApp',
    data,
  };
  return postJson(params);
}