import request from '@/common/utils/requestJS/request'
import { httpRequest } from '../../request/index';


export const getSelectLists = (data) => {
    return httpRequest({
        url: '/FsHarmony/forward/common/RISK_AGENT/sort/getSelectLists',
        method: 'get',
        data: data,
        showLoading: true,
    })
}