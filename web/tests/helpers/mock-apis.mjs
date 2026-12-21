export const apiCalls = []

const defaultHandlers = {
  agentConversationById: async () => ({ id: 'conv-1', status: 'idle', messages: [] }),
  listConversationWorkspaceFiles: async () => ({ result: [] }),
  listConversationTasks: async () => ({ tasks: [] }),
  cancelConversationTask: async (conversationId, sessionId) => ({
    conversationId,
    tasks: [{ sessionId, status: 'stopped' }]
  }),
  sessionsRetryApi: async () => ({}),
  sessionsRespondApi: async () => ({})
}

let handlers = { ...defaultHandlers }

export function setApiHandlers(overrides) {
  handlers = { ...defaultHandlers, ...overrides }
}

export function resetApiMocks() {
  apiCalls.length = 0
  handlers = { ...defaultHandlers }
}

export async function agentConversationById(...args) {
  apiCalls.push({ name: 'agentConversationById', args })
  return handlers.agentConversationById(...args)
}

export async function listConversationWorkspaceFiles(...args) {
  apiCalls.push({ name: 'listConversationWorkspaceFiles', args })
  return handlers.listConversationWorkspaceFiles(...args)
}

export async function listConversationTasks(...args) {
  apiCalls.push({ name: 'listConversationTasks', args })
  return handlers.listConversationTasks(...args)
}

export async function cancelConversationTask(...args) {
  apiCalls.push({ name: 'cancelConversationTask', args })
  return handlers.cancelConversationTask(...args)
}

export async function sessionsRetryApi(...args) {
  apiCalls.push({ name: 'sessionsRetryApi', args })
  return handlers.sessionsRetryApi(...args)
}

export async function sessionsRespondApi(...args) {
  apiCalls.push({ name: 'sessionsRespondApi', args })
  return handlers.sessionsRespondApi(...args)
}

export async function fetchWorkspaceFilePreviewUrl() {
  return { result: '' }
}

export async function downloadWorkspaceFile() {}
