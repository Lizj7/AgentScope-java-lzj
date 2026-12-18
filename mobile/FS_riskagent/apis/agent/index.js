import request from '@/common/utils/requestJS/request'
import { httpRequest } from '../../request/index';
import { fetchEventSource } from "fetch-event-source-sse";


export const agentConversationById = (data) => {
    const { id, showLoading = false, ...rest } = data || {};
    return httpRequest({
        // url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${id}`,
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/mobile/${id}`,
        method: 'get',
        data: { id, ...rest },
        showLoading,
    })
}

export const agentWhiteList = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/whiteList/mcp/huiyan/search',
        method: 'post',
        data: data,
        showLoading: true,
    })
}

export const agentList = (data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/agents`,
        method: 'get',
        data: data,
        showLoading: true,
    })
}

export const agentModel = (data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/models`,
        method: 'get',
        data: data,
        showLoading: true,
    })
}

export const agentStop = (id, data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${id}/stop`,
        method: 'post',
        data: data,
        showLoading: true,
    })
}

export const agentCreate = (data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations`,
        method: 'post',
        data: data,
        showLoading: true,
    })
}
 

export const agentSend = (token, operNo, id, data, onEvent, signal) => {
    let url =`/FsHarmony/ai/common/aigcQa?downloadtoken=${token}&downloadoperno=${operNo}`;
    url = 'http://192.68.70.61:7443' + url;
    return onEvent ? 
    fetchEventSource(url, {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify({
            headerData: {
                "Content-Type": 'application/json;charset=UTF-8',
                "token": token
            },
            requestMethod: 'POST',
            urlKey: "HYL_URL_RISK_AGENT",
            urlPath: `/api/v1/conversations/${id}/messages/stream`,
            bodyData: data
        }),
        signal: signal,
        onopen: async (event) => {
            onEvent(event);
        },
        onmessage:(e)=>{
            console.log(e)
        },
        onerror:(e)=>{

            console.log(e)
        },
        onclose:(e)=>{
            
            console.log(e)
        }
    }) :
    httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${id}/messages`,
        method: 'post',
        data: data,
        showLoading: true,
    });
}

// 图片上传
export const agentUploadImg = (data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/skills/uploadImagePhone`,
        method: 'post',
        data: data,
        showLoading: true,
    });
}

// 图片预览
export const agentImgPreview = (data) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/skills/previewFile`,
        method: 'get',
        data: data,
        showLoading: true,
    })
}

// 查询当前对话的子任务实时看板（含运行/排队/待审计数、排队位次与关联产物）
export const listConversationTasks = (conversationId) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/tasks`,
        method: 'get',
        data: {},
        showLoading: false,
    })
}

// 取消排队中或停止运行中的指定子任务
export const cancelConversationTask = (conversationId, sessionId, reason) => {
    const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/tasks/${sessionId}/cancel${query}`,
        method: 'post',
        data: reason ? { reason } : {},
        showLoading: false,
    })
}

// 查询当前对话工作区下的统一产物文件列表（子任务 output/ + supervisor/ 汇总 + 受控归档）
export const listConversationWorkspaceFiles = (conversationId) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/workspace/files`,
        method: 'get',
        data: {},
        showLoading: false,
    })
}

// 移动端工作区产物预览
export const previewMobileWorkspaceFile = (conversationId, sessionId, target) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/utility/mobile/filePreview',
        method: 'post',
        data: { conversationId, sessionId, target },
        showLoading: false,
    })
}

// 重试已失败的子任务会话
export const retryAgentSession = (sessionId) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/sessions/${sessionId}/retry`,
        method: 'post',
        data: {},
        showLoading: false,
    })
}

// 提交子任务人工检查点确认响应
export const respondHumanInteraction = (sessionId, interactionId, response) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/sessions/${sessionId}/interactions/${interactionId}/respond`,
        method: 'post',
        data: { response },
        showLoading: false,
    })
}

// 归档指定历史会话
export const archiveConversation = (conversationId) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/archive`,
        method: 'post',
        data: {},
        showLoading: false,
    })
}

// 取消归档指定历史会话
export const unarchiveConversation = (conversationId) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/unarchive`,
        method: 'post',
        data: {},
        showLoading: false,
    })
}

// 重命名指定历史会话标题
export const renameConversation = (conversationId, title) => {
    return httpRequest({
        url: `/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations/${conversationId}/rename`,
        method: 'post',
        data: { title },
        showLoading: false,
    })
}

// 模糊搜索可发送的收件人操作员列表
export const searchOperList = (keyword) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/lucene/searchOperList',
        method: 'get',
        data: { keyword },
        showLoading: false,
    })
}

// 发送 PDF 报告邮件
export const sendPdfReportMail = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/utility/mail/sendPdfReportMail',
        method: 'post',
        data,
        showLoading: true,
        showBizError: false
    })
}

