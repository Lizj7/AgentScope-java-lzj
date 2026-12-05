import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";

export function checkPathIsDup(data) {
  const params = {
    url: '/sys/menu/findPathIsDup',
    data,
  };
  return postJson(params);
}

export function findNameIsDup(data) {
  const params = {
    url: '/sys/menu/findNameIsDup',
    data,
  };
  return postJson(params);
}

export function cryptogetMenuAllTree(data) {
  const params = {
    url: '/sys/menu/crypto/findMenuTree',
    data,
  };
  return get(params);
}

export function getMenuAllTree(data) {
  const params = {
    url: '/sys/menu/findMenuTree',
    data,
  };
  return get(params);
}

export function checkCancelMenu(data) {
  const params = {
    url: '/sys/menu/updateMenuFlagCondition',
    data,
  };
  return get(params);
}

export function confirmCancelMenu(data) {
  const params = {
    url: '/sys/menu/updateMenuFlag',
    data,
  };
  return get(params);
}

export function delMenuRoleByMenuId(data) {
  const params = {
    url: '/sys/menu/updateRolesMenu',
    data,
  };
  return get(params);
}

export function addMenu(data) {
  const params = {
    url: '/sys/menu/addMenu',
    data,
  };
  return postJson(params);
}

export function updateMenu(data) {
  const params = {
    url: '/sys/menu/updateMenu',
    data,
  };
  return postJson(params);
}

export function getMenuList(data) {
  const params = {
    url: '/sys/menu/findMenuByParentId',
    data,
  };
  return get(params);
}

export function getMenuId(data) {
  const params = {
    url: '/sys/menu/findMenuIdChannel',
    data,
  };
  return get(params);
}

export function findChildrenById(data) {
  const params = {
    url: '/sys/menu/findChildrenById',
    data,
  };
  return get(params);
}

export function getBindMenuRoles(data) {
  const params = {
    url: '/sys/role/findRoleById',
    data,
  };
  return get(params);
}

export function findAllMenu(data) {
  const params = {
    url: '/sys/menu/crypto/findAllMenu',
    data,
  };
  return get(params);
}

export function getMenuCryptoListByRoles(data) {
  const params = {
    url: '/sys/menu/crypto/findAllMenu',
    data,
  };
  return get(params);
}
