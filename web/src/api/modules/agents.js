import { request } from '../client'
export const agentsApi = {
  list: (signal) => request('/agents', { signal }),
  create: (body) => request('/agents', {
    method: 'POST', body: JSON.stringify(body),
  }),
  update: (id, body) => request(`/agents/${id}`, {
    method: 'PUT', body: JSON.stringify(body),
  }),
}
