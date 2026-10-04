import { request } from '../client'
export const sessionsApi = {
  list: (signal) => request('/sessions', { signal }),
  get: (id, signal) => request(`/sessions/${id}`, { signal }),
  create: (body) => request('/sessions', {
    method: 'POST', body: JSON.stringify(body),
  }),
  retry: (id) => request(`/sessions/${id}/retry`, { method: 'POST' }),
  respond: (sessionId, interactionId, response) => request(`/sessions/${sessionId}/interactions/${interactionId}/respond`, {
    method: 'POST', body: JSON.stringify({ response }),
  }),
}
