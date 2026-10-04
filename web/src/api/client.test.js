import { afterEach, describe, expect, it, vi } from 'vitest'
import { errorDetailMessage, request } from './client'
describe('API error details', () => {
  it.each([
    ['plain', 'plain'],
    [['invalid'], '["invalid"]'],
    [{ field: 'invalid' }, '{"field":"invalid"}'],
  ])('normalizes %j', (detail, expected) => {
    expect(errorDetailMessage(detail, 'fallback')).toBe(expected)
  })
  it('describes cutover protection without exposing raw JSON', () => {
    expect(errorDetailMessage({
      code: 'cutover_blocked',
      mode: 'DRAIN',
      message: 'Java session creation is blocked',
    }, 'fallback')).toBe('系统当前处于 DRAIN 模式，暂不允许创建新任务。')
  })
})
describe('file transfer', () => {
  afterEach(() => vi.unstubAllGlobals())
  it('lets the browser supply multipart boundaries', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, status: 201, json: async () => ({ id: 'asset' }) })
    vi.stubGlobal('fetch', fetchMock)
    const body = new FormData()
    body.append('file', new Blob([new Uint8Array([0, 255, 128])]), 'logo.png')
    await request('/skill-builder/sessions/draft/assets', { method: 'POST', body })
    const options = fetchMock.mock.calls[0][1]
    expect(options.body).toBe(body)
    expect(new Headers(options.headers).has('Content-Type')).toBe(false)
  })
  it('returns binary downloads as blobs', async () => {
    const blob = new Blob([new Uint8Array([0, 255, 128])])
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: true, status: 200, blob: async () => blob }))
    expect(await request('/skills/skill/versions/version/package.zip', {}, 30_000, 'blob')).toBe(blob)
  })
})
