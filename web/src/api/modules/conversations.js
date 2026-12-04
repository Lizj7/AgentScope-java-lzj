import { request, requestEvents } from '../client'
export const conversationsApi = {
  list: (signal) => request('/conversations', { signal }),
  agentOptions: () => request('/conversations/agent-options'),
  get: (id, signal) => request(`/conversations/${id}`, { signal }),
  create: (modelName) => request('/conversations', { method: 'POST', body: JSON.stringify({ model_name: modelName }) }),
  send: (id, body, onEvent, signal) => onEvent
    ? requestEvents(`/conversations/${id}/messages/stream`, body, onEvent, signal)
    : request(`/conversations/${id}/messages`, {
    method: 'POST', body: JSON.stringify(body),
  }, 210_000),
}
