import { request, downloadFile } from '../client'
export const skillsApi = {
  list: (signal) => request('/skills', { signal }),
  delete: (skillId) => request(`/skills/${skillId}`, { method: 'DELETE' }),
  deleteVersion: (skillId, versionId) => request(`/skills/${skillId}/versions/${versionId}`, { method: 'DELETE' }),
  create: (body) => request('/skills', {
    method: 'POST', body: JSON.stringify(body),
  }),
  importVersion: (skillId, file) => {
    const body = new FormData()
    body.append('file', file)
    return request(`/skills/${skillId}/versions/import`, { method: 'POST', body }, 120_000)
  },
  downloadPackage: (skillId, versionId, filename) => downloadFile(`/skills/${skillId}/versions/${versionId}/package.zip`, filename),
  downloadAsset: (skillId, versionId, assetId, filename) => downloadFile(`/skills/${skillId}/versions/${versionId}/assets/${assetId}/download`, filename),
  createVersion: (skillId, body) => request(`/skills/${skillId}/versions`, {
    method: 'POST', body: JSON.stringify(body),
  }),
}
