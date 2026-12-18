import {
  postJson,
  postFile,
  postForm,
  getFile,
  putJson,
  get,
} from "../../plugin/request";

export function agentsViewListApi(data) {
    const params = {
        url: `/api/v1/agents`,
        data
    };
    return get(params);
}

export function agentsViewCreateApi(data) {
    const params = {
        url: "/api/v1/agents",
        data
    };
    return postJson(params);
}

export function agentsViewUpdateApi(id, data) {
    const params = {
        url: `/api/v1/agents/${id}`,
        data
    };
    return putJson(params);
}

export function skillsListApi() {
    const params = {
        url: "/api/v1/skills",
    };
    return get(params);
}

export function findRoleList() {
    const params = {
        url: "/role/findRoleList",
    };
    return get(params);
}