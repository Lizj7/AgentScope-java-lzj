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

export async function readEventStream(reader, onEvent) {
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    while (true) {
      const { value, done } = await reader.read()
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      let boundary
      while ((boundary = /\r?\n\r?\n/.exec(buffer))) {
        const frame = buffer.slice(0, boundary.index)
        buffer = buffer.slice(boundary.index + boundary[0].length)
        let type = 'message'
        const data = []
        for (const line of frame.split(/\r?\n/)) {
          if (line.startsWith('event:')) type = line.slice(6).trim()
          if (line.startsWith('data:')) data.push(line.slice(5).trimStart())
        }
        if (data.length) onEvent({ type, data: JSON.parse(data.join('\n')) })
      }
      if (done) break
    }
  }
  finally { reader.releaseLock() }
}

export async function requestEvents(path, body, onEvent, externalSignal) {
  const timeoutController = new AbortController()
  const timer = window.setTimeout(() => timeoutController.abort(), 210_000)
  const signal = externalSignal ? AbortSignal.any([externalSignal, timeoutController.signal]) : timeoutController.signal
  let completed
  try {
    const response = await fetch(`${API_BASE}${path}`, {
      method: 'POST', signal, headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
      body: JSON.stringify(body),
    })
    if (!response.ok) {
      const error = await response.json().catch(() => ({ detail: response.statusText }))
      throw new ApiError(errorDetailMessage(error.detail, response.statusText), response.status, error.detail)
    }
    if (!response.body || !response.headers.get('Content-Type')?.includes('text/event-stream'))
      throw new Error('服务未返回流式响应，请刷新页面后重试。')
    await readEventStream(response.body.getReader(), event => {
      if (event.type === 'error') throw new Error(event.data.message || '回复生成失败')
      if (event.type === 'complete') completed = event.data
      onEvent(event)
    })
    if (!completed) throw new Error('回复连接已断开，正在读取已保存的消息。')
    return completed
  }
  catch (error) {
    if (timeoutController.signal.aborted && !externalSignal?.aborted) throw new Error('回复生成超时，请查看已保存的消息。')
    throw error
  }
  finally { window.clearTimeout(timer) }
}
