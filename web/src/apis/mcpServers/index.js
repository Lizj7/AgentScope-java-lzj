import {
  postJson,
  postFile,
  postForm,
  getFile,
  putJson,
  get,
} from "../../plugin/request";

export function mcpServersListApi() {
    const params = {
        url: "/api/v1/mcp-servers",
    };
    return get(params);
}

export function mcpServersCreateApi(data) {
    const params = {
        url: "/api/v1/mcp-servers",
        data
    };
    return postJson(params);
}

export function mcpServersTestApi(id) {
    const params = {
        url: `/api/v1/mcp-servers/${id}/test`,
    };
    return postJson(params);
}

export function mcpServersUpdateApi(id, data) {
    const params = {
        url: `/api/v1/mcp-servers/${id}`,
        data
    };
    return putJson(params);
}