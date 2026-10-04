import { request } from '../client'
export const healthApi = {
  get: (signal) => request('/health', { signal }),
}
