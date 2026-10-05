import { request } from '../client'
export const modelsApi = {
  list: () => request('/models'),
}
