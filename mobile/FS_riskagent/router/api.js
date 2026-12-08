import { httpRequest } from '../request/index'

export const conversations = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations',
        method: 'get',
        data: data,
        showLoading: true,
    })
}
export const recognize = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/utility/imageParse/recognize',
        method: 'POST',
        data: data,
        showLoading: true,
    })
}

export const conversationsPost = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/api/v1/conversations',
        method: 'POST',
        data: data,
        showLoading: true,
    })
}

export const listCustomers = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/whiteList/mcp/riskPatrol/listCustomers',
        method: 'POST',
        data: data,
        showLoading: true,
    })
}
