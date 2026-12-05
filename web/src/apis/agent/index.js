import {
  postJson,
  postFile,
  postForm,
  getFile,
  get,
  download,
  download1,
  requestEvents
} from "../../plugin/request";

export function agentList(data) {
  const params = {
    url: '/api/v1/agents',
    data,
  };
  return get(params);
}

export function agentModel() {
  const params = {
    url: '/api/v1/models',
  };
  return get(params);
}

export function agentConversation(data) {
  const params = {
    url: '/api/v1/conversations',
    data,
  };
  return get(params);
}

export function agentCreate(data) {
  const params = {
    url: '/api/v1/conversations',
    data,
  };
  return postJson(params);
}

export function agentSend(id, data, onEvent, signal) {
  const params = {
    url: `/api/v1/conversations/${id}/messages`,
    data,
  };
  return onEvent ?
  requestEvents(`/api/v1/conversations/${id}/messages/stream`, data, onEvent, signal)
  : postJson(params);
}

export function agentConversationById(data) {
  const { id } = data;
  const params = {
    url: `/api/v1/conversations/${id}`
  };
  return get(params);
}

export function agentWhiteList(data) {
  const params = {
    url: '/whiteList/mcp/huiyan/search',
    data,
  };
  return postJson(params);
}

export function agentListCustomers(data) {
  const params = {
    url: '/whiteList/mcp/riskPatrol/listCustomers',
    data,
  };
  return postJson(params);
}
export function agentListReports(data) {
  const params = {
    url: '/whiteList/mcp/riskPatrol/listReports',
    data,
  };
  return postJson(params);
}
export function agentStop(id, data) {
  const params = {
    url: `/api/v1/conversations/${id}/stop`,
    data,
  };
  return postJson(params);
}
export function exportCustomers(data) {
  const params = {
    url: `/whiteList/mcp/riskPatrol/exportCustomers`,
    data,
  };
  return download1(params,true);
}
export function listUidsByConversation(data) {
  const params = {
    url: `/whiteList/mcp/riskPatrol/listUidsByConversation`,
    data,
  };
  return postJson(params);
}
export function imageParserRcognize(data) {
  const params = {
    url: `/utility/imageParse/recognize`,
    data,
  };
  return postFile(params);
}
export function uploadImage(data) {
  const params = {
    url: `/api/v1/skills/uploadImage`,
    data,
  };
  return postFile(params);
}
export function previewFile(data) {
  const params = {
    url: '/api/v1/skills/previewFile',
    data,
  };
  return get(params);
}
export function msgPushUsers(data) {
  const params = {
    url: `/utility/msgPush/notifyTaskToUsers`,
    data,
  };
  return postJson(params);
}
export function searchOperList(data) {
  const params = {
    url: `/lucene/searchOperList`,
    data,
  };
  return get(params);
}