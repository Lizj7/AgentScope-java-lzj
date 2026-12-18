import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";

export function getRolesList(data) {
  const params = {
    url: '/sys/role/findRoleList',
    data,
  };
  return postJson(params);
}

export function findRoleByMenuNo(data) {
  const params = {
    url: '/sys/role/findRoleByMenuNo',
    data,
  };
  return postJson(params);
}

export function cryptoAddRoleByMenuNo(data) {
  const params = {
    url: '/sys/menu/crypto/addRoleByMenuNo',
    data,
  };
  return postJson(params);
}

export function cryptoupdateRolesMenuOne(data) {
  const params = {
    url: '/sys/menu/crypto/updateRolesMenuOne',
    data,
  };
  return get(params);
}

export function dismissRole(data) {
  const params = {
    url: '/sys/posRoles/deletePosRoles',
    data,
  };
  return get(params);
}

export function delRoleByRolesNumber(data) {
  const params = {
    url: '/sys/role/updateRoleByRoleNo',
    data,
  };
  return get(params);
}

export function dismissRoleAndPerson(data) {
  const params = {
    url: '/sys/role/deleteOperRoles',
    data,
  };
  return get(params);
}

export function getSaveRole(data) {
  const params = {
    url: '/sys/role/updateRole',
    data,
  };
  return postJson(params);
}

export function addRole(data) {
  const params = {
    url: '/sys/role/addRole',
    data,
  };
  return postJson(params);
}

export function getRoleDetail(roleNo) {
  const params = {
    url: '/sys/role/findRoleByRoleNo/' + roleNo,
  };
  return get(params);
}