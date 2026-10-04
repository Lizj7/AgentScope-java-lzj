import { request } from '../client'
export const mcpServersApi = {
  list: (signal) => request('/mcp-servers', { signal }),
  create: (body) => request('/mcp-servers', {
    method: 'POST', body: JSON.stringify(body),
  }),
  update: (id, body) => request(`/mcp-servers/${id}`, {
    method: 'PUT', body: JSON.stringify(body),
  }),
  test: (id) => request(`/mcp-servers/${id}/test`, {
    method: 'POST',
  }, 60_000),
}
