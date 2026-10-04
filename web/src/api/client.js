const API_BASE = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/$/, '')
export class ApiError extends Error {
  constructor(message, status, detail) {
    super(message)
    this.status = status
    this.detail = detail
    this.name = 'ApiError'
  }
}
export function errorDetailMessage(detail, fallback) {
  if (typeof detail === 'string')
    return detail
  if (detail === undefined || detail === null)
    return fallback
  if (typeof detail === 'object' && !Array.isArray(detail)) {
    const value = detail
    if (value.code === 'cutover_blocked') {
      const mode = typeof value.mode === 'string' ? value.mode : '受保护'
      return `系统当前处于 ${mode} 模式，暂不允许创建新任务。`
    }
    if (typeof value.message === 'string')
      return value.message
  }
  try {
    return JSON.stringify(detail)
  }
  catch {
    return fallback
  }
}
export async function request(path, init = {}, timeoutMs = 30_000, responseType = 'json') {
  const timeoutController = new AbortController()
  const timeout = window.setTimeout(() => timeoutController.abort(), timeoutMs)
  const signal = init.signal
    ? AbortSignal.any([init.signal, timeoutController.signal])
    : timeoutController.signal
  try {
    const response = await fetch(`${API_BASE}${path}`, {
      ...init,
      signal,
      headers: {
        ...(init.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
        ...init.headers,
      },
    })
    if (!response.ok) {
      const body = await response.json().catch(() => ({ detail: response.statusText }))
      throw new ApiError(errorDetailMessage(body.detail, response.statusText || `HTTP ${response.status}`), response.status, body.detail)
    }
    if (response.status === 204)
      return undefined
    return responseType === 'blob' ? await response.blob() : await response.json()
  }
  catch (error) {
    if (timeoutController.signal.aborted && !(init.signal?.aborted)) {
      throw new Error('请求超时，请稍后重试')
    }
    throw error
  }
  finally {
    window.clearTimeout(timeout)
  }
}
export async function downloadFile(path, filename) {
  const blob = await request(path, {}, 120_000, 'blob')
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.append(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
