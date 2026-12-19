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

/** 查询当前对话的 Claw 子任务看板（含实时排队位次与关联产物）。 */
export function listConversationTasks(conversationId) {
  return get({
    url: `/api/v1/conversations/${conversationId}/tasks`,
  });
}

/** 取消排队中或停止运行中的指定子任务。 */
export function cancelConversationTask(conversationId, sessionId, reason) {
  return postJson({
    url: `/api/v1/conversations/${conversationId}/tasks/${sessionId}/cancel`,
    params: reason ? { reason } : undefined,
  });
}

/** 查询当前对话下的全部受控归档产物（含子任务 PDF 与主智能体 MD 文档）。 */
export function listConversationArtifacts(conversationId) {
  return get({
    url: `/api/v1/conversations/${conversationId}/artifacts`,
  });
}

/** 下载当前对话下的指定归档产物。 */
export function downloadConversationArtifact(conversationId, artifactId) {
  return download1({
    method: 'get',
    url: `/api/v1/conversations/${conversationId}/artifacts/${artifactId}/download`,
  });
}

/** 查询当前对话工作区下的统一产物文件列表（NAS output/ + supervisor/ + 受控归档）。 */
export function listConversationWorkspaceFiles(conversationId) {
  return get({
    url: `/api/v1/conversations/${conversationId}/workspace/files`,
  });
}

/** 获取工作区文件预览地址（后端返回可直接打开的 URL）。 */
export function fetchWorkspaceFilePreviewUrl({ conversationId, target, sessionId }) {
  return postJson({
    url: `/utility/pc/filePreview`,
    data: { conversationId, target, sessionId },
  });
}

/** 下载工作区受控路径文件。 */
export function downloadWorkspaceFile(conversationId, target) {
  return download1({
    method: 'get',
    url: `/api/v1/conversations/${conversationId}/workspace/file`,
    params: { target },
  });
}

/** 归档指定历史会话。 */
export function archiveConversation(conversationId) {
  return postJson({
    url: `/api/v1/conversations/${conversationId}/archive`,
  });
}

/** 取消归档指定历史会话（还原至正常会话列表）。 */
export function unarchiveConversation(conversationId) {
  return postJson({
    url: `/api/v1/conversations/${conversationId}/unarchive`,
  });
}

/** 重命名指定历史会话标题。 */
export function renameConversation(conversationId, title) {
  return postJson({
    url: `/api/v1/conversations/${conversationId}/rename`,
    data: { title },
  });
}

/** 发送 PDF 报告邮件（支持多个收件操作员与附件文件）。 */
export function sendPdfReportMail(data) {
  return postJson({
    url: `/utility/mail/sendPdfReportMail`,
    data,
  });
}