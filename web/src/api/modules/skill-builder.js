import { request, downloadFile } from '../client'
export const skillBuilderApi = {
  list: (signal) => request('/skill-builder/sessions', { signal }),
  get: (id) => request(`/skill-builder/sessions/${id}`),
  create: (initialMessage) => request('/skill-builder/sessions', {
    method: 'POST', body: JSON.stringify({ initial_message: initialMessage }),
  }, 120_000),
  send: (id, content) => request(`/skill-builder/sessions/${id}/messages`, { method: 'POST', body: JSON.stringify({ content }) }, 120_000),
  updateDraft: (id, body) => request(`/skill-builder/sessions/${id}/draft`, {
    method: 'PUT', body: JSON.stringify(body),
  }),
  uploadAsset: (id, body) => request(`/skill-builder/sessions/${id}/assets`, {
    method: 'POST', body: JSON.stringify(body),
  }),
  uploadFile: (id, resourceType, relativePath, file) => {
    const body = new FormData()
    body.append('file', file)
    body.append('resource_type', resourceType)
    body.append('relative_path', relativePath)
    return request(`/skill-builder/sessions/${id}/assets`, { method: 'POST', body }, 120_000)
  },
  importPackage: (file) => {
    const body = new FormData()
    body.append('file', file)
    return request('/skill-builder/sessions/import', { method: 'POST', body }, 120_000)
  },
  downloadPackage: (id) => downloadFile(`/skill-builder/sessions/${id}/package.zip`, 'skill.zip'),
  downloadAsset: (id, assetId, filename) => downloadFile(`/skill-builder/sessions/${id}/assets/${assetId}/download`, filename),
  deleteAsset: (sessionId, assetId) => request(`/skill-builder/sessions/${sessionId}/assets/${assetId}`, { method: 'DELETE' }),
  publish: (id, body, existingSkillId) => request(existingSkillId
    ? `/skill-builder/sessions/${id}/publish-version/${existingSkillId}`
    : `/skill-builder/sessions/${id}/publish`, {
    method: 'POST', body: JSON.stringify(body),
  }),
}
