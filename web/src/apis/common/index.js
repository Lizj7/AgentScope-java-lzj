import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
} from "../../plugin/request";

/*
 * loginDev
 * */
export function loginApi(data) {
  const params = {
    // url: '/sso/login',
    url: "/sso/V2/login",
    data,
  };
  return postJson(params);
}
/**
 * 解析token获取操作员编号
 */
export function getOperNoByToken(data) {
    const params = {
        url: '/jwt/getJwtOperNo',
        data,
        baseURL: '/micro-risk-auth-check'
    };
    return get(params);
}
/*
 * 虚拟账号认证登录
 * */
export function loginApiLocal(data) {
  const params = {
    url: "/risk-manage/jwt/createManageJwtToken",
    data,
  };
  return get(params, true);
}
/*
 * 字典
 * */
export function getSelectMap(data) {
  const params = {
    url: "/collateral/common/sort/getInitSelect",
    data,
  };
  return postJson(params, true);
}
export function getSelectList(data) {
    const params = {
        url: '/sort/getSelectList',
        data
    };
    return get(params, true);
}

export function getSelectLists(data) {
  const params = {
      url: '/sort/getSelectLists',
      data
  };
  return get(params, true);
}
/*
 * 菜单
 * */
export function findByAppNoAndRoles(data) {
  const params = {
    url: '/sys/menu/findByAppNoAndRolesApp',
    baseURL: '/micro-risk-auth-check',
    data,
  };
  return get(params, true);
}
/*
 * 菜单
 * */
export function getConfRoleNo(data) {
  const params = {
    url: "/risk-manage/role/getConfRoleNo",
    data,
  };
  return get(params, true);
}
/*
 * 菜单
 * */
export function findByAppNoAndRolesByRoleNo(data) {
  const params = {
    url: "/risk-manage/menu/findByAppNoAndRolesByRoleNo",
    data,
  };
  return get(params, true);
}
/**
 * 获取所有菜单和按钮
 */
export function findMenuTree(data) {
  const params = {
    url: "/sys/menu/findMenuTree",
    data,
    baseURL: "/micro-risk-auth-check",
  };
  return get(params, true);
}
/*
 * 获取操作员基础信息
 * */
export function getOperBaseInfo(data) {
  const params = {
    url: '/sys/operInfo/findOperInfo',
    baseURL: "/micro-risk-auth-check",
    data,
  };
  return get(params, true);
}
/*
 * 获取操作员基础信息
 * */
export function getSessionId(data) {
  const params = {
    url: "/risk-manage/getSessionId",
    data,
  };
  return get(params, true);
}
/*
 * 内存总量
 * */
export function totalMemory(data) {
  const params = {
    url: "/oshi/totalMemory",
    data,
  };
  return get(params, true);
}

/**
 * 字典（父子）----级联----同步
 *    topSort:字典表编号
 *    cacheName:字典表名字
 * }
 */
export function getTreeByTopSort(data) {
  const params = {
    url: "/sort/getTreeByTopSort",
    data,
  };
  return postJson(params, true);
}

/**
 * 字典（父子）----级联
 *    topSort:字典表编号
 *    cacheName:字典表名字
 *    fatherSort:上级字典表编号
 * }
 */
export function getSelectSelfKidsMap(data) {
  const params = {
    url: "/sort/getSelectSelfKidsList",
    data,
  };
  return postJson(params, true);
}

/**
 * 根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
 *
 * topSort 字典名称
 * fatherSort 当前选中值的父节点编码
 * appName 应用名称
 */
export function getSingleCascadeSelect(data) {
  const params = {
    url: "/sort/getSingleCascadeSelect",
    data,
  };
  return postJson(params, true);
}

/**
 * 根据多个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
 *
 * topSort 字典名称
 * fatherSort 当前选中值的父节点编码
 * topDesc 应用名称
 * appName 应用名称
 */
export function getMultipleCascadeSelect(data) {
  const params = {
    url: "/sort/getMultipleCascadeSelect",
    data,
  };
  return postJson(params, true);
}

/**
 * 模糊匹配
 */
export function remoteMethodApi(data, type, baseURL = "risk-manage") {
  const urlObj = {
    oper: "/lucene/searchAllOper", //操作员
    cust: "/lucene/searchAllCust", //客户
    node: "/lucene/searchNode", //机构
    post: "/lucene/searchAllPost", //应用岗位
    indicator: "/indicator/search", //指标
    prod: "/lucene/searchProduct", //产品
    nodeArea: "/lucene/searchNodeArea", //核算网点
  };
  const params = {
    url: "/" + baseURL + urlObj[type],
    data,
  };
  return ["node", "indicator"].includes(type)
    ? postJson(params, true)
    : get(params, true);
}

/*
 * 机构树，懒加载
 * */
export function getNodeTree(data, baseURL = "risk-agent") {
  const { id } = data;
  const params = {
    url: "/" + baseURL + "/node/getNodeTree",
    data: {
      ...data,
      ...(() =>
        id
          ? {}
          : {
            rootShow: true,
          })(), //id - 请求对应机构id的子机构list
    },
  };
  return postJson(params, true);
}
/*
 * 模糊查询机构
 * */
export function searchOrg(
  { customerNameSearch = "", isLimitAuth = true, showFatherNode = true },
  baseURL = "rrisk-agent",
) {
  const params = {
    url: "/" + baseURL + "/lucene/searchNode",
    data: {
      customerNameSearch, //模糊匹配字段
      isLimitAuth, //传true控制为当前操作员的机构树范围内查询
      showFatherNode, // 获取再上一级机构，为了找到当前机构的节点(当isLimitAuth为true时生效)
    },
  };
  return postJson(params, true);
}
/*
 * 获取系统名称
 * */
export function getApplicationName(data) {
  const params = {
    url: "/login/getApplicationName",
    data,
  };
  return get(params, true);
}
/*
 * 上传文件
 * */
export function uploadFile(data) {
  const params = {
    url: "/file/uploadFile",
    data,
  };
  return postFile(params, true);
}
/*
 * 下载文件
 * */
export function downloadFile(data) {
  const params = {
    url: `/file/downloadFile?fileSerialNo=${data.fileSerialNo}`,
    method: "get",
  };
  return getFile(params);
}
/*
 *  预览文件地址
 * */
export function directAccessFiles(data) {
  const params = {
    url: "/file/directAccessFiles",
    data,
  };
  return get(params, true);
}

/*
 *  预览文件地址
 * */
export function selectOnlinePath(data) {
  const params = {
    url: "/file/selectOnlinePath",
    data,
  };
  return postJson(params, true);
}

/*
 *  查询文件名 fileSerialNo
 * */
export function selectById(data) {
  const params = {
    url: "/file/selectById",
    data,
  };
  return get(params, true);
}
/*
 *  查询文件 fileSerialNos
 * */
export function selectBatchIds(data) {
  const params = {
    url: "/file/selectBatchIds",
    data,
  };
  return get(params, true);
}
/*
 *  删除文件 fileSerialNo
 * */
export function deleteById(data) {
  const params = {
    url: "/file/deleteById",
    data,
  };
  return get(params, true);
}
/*
 * 批量删除文件 fileSerialNos
 * */
export function deleteBatchIds(data) {
  const params = {
    url: "/file/deleteBatchIds",
    data,
  };
  return get(params, true);
}
/*
 *  删除文件 fileSerialNo
 * */
export function softDeleteById(data) {
  const params = {
    url: "/file/softDeleteById",
    data,
  };
  return get(params, true);
}
/*
 * 批量删除文件 fileSerialNos
 * */
export function softDeleteByIds(data) {
  const params = {
    url: "/file/softDeleteBatchIds",
    data,
  };
  return get(params, true);
}

/**
 * 获取公共图形
 * {
  "graphId":6
}
 */
export function commonChart(data) {
  const params = {
    url: "/autochart/autochart",
    data,
  };
  return postJson(params, true);
}

/**
 * 权限控制
 */
export function findButtonsByRoles(data) {
  const params = {
    url: '/sys/menu/findButtonsByRolesV2',
    data,
    baseURL: "/micro-risk-auth-check",
  };
  return get(params, true);
}

/**
 * 权限控制
 */
export function findButtonsByRolesV3(data) {
  const params = {
    url: "/sys/menu/findButtonsByRolesV3",
    data,
    baseURL: "/micro-risk-auth-check",
  };
  return get(params, true);
}
/**
 * 获取角色下操作员
 */
export function findOperByRoleNo(data) {
  const params = {
    url: "/sys/oper/findOperByRoleNo",
    data,
    baseURL: "/micro-risk-auth-check",
  };
  return postJson(params, true);
}
/**
 * 权限控制(由当前角色控制)
 */
export function findButtonsByRolesV5(data) {
  const params = {
    url: "/menu/findButtonsByRolesV5",
    data,
  };
  return get(params, true);
}
/*
 *  获取table字段
 * */
export function getHideFields(data) {
  const params = {
    url: "/risk-manage-config/getHideFields",
    data,
  };
  return get(params, true);
}
/*
 *  保存或更新隐藏字段table
 * */
export function saveOrupdate(data) {
  const params = {
    url: "/risk-manage-config/saveOrupdate",
    data,
  };
  return postJson(params, true);
}
// 获取操作员基础信息
export function getOperMap(data) {
  const params = {
    url: "/risk-manage/login/getOperMap",
    data,
  };
  return postJson(params, true);
}

// 获取可见角色
export function findRoleListNotPage(data) {
  const params = {
    url: "/risk-manage/role/findRoleListNotPage",
    data,
  };
  return postJson(params, true);
}
// 获取机构树 （可查询nodeNo）
export function getNodeTreeAll(data) {
  const params = {
    url: "/risk-manage/node/getNodeTreeAll",
    data,
  };
  return get(params, true);
}

// 获取菜单收藏
export function findMenuByOper(data) {
  const params = {
    url: "/menu/findMenuByOper",
    data,
  };
  return get(params, true);
}

// 添加菜单收藏
export function addMenuByOperNo(data) {
  const params = {
    url: "/menu/addMenuByOperNo",
    data,
  };
  return postJson(params, true);
}

// 取消菜单收藏
export function updateMenuByOperNo(data) {
  const params = {
    url: "/menu/updateMenuByOperNo",
    data,
  };
  return postJson(params, true);
}
