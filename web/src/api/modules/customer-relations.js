import { request } from '../client'
export const customerRelationsApi = {
  list: (keyword = '', signal) => request(`/customer-relations${keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''}`, { signal }),
}
