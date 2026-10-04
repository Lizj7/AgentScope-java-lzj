import { afterEach, describe, expect, it, vi } from 'vitest'
import { sessionsApi } from './sessions'
import { ApiError } from '../client'
import fixture from '../../test/fixtures/customer-relation-v1.json'
import { buildReviewResponse, parseRelationshipReview } from '../../utils/review'
afterEach(() => vi.unstubAllGlobals())
describe('human response API contract', () => {
  it('posts the versioned response envelope and returns the resumed session', async () => {
    const resumed = { id: 's1', status: 'running', pending_interaction: null }
    const fetch = vi.fn().mockResolvedValue(new Response(JSON.stringify(resumed)))
    vi.stubGlobal('fetch', fetch)
    const response = buildReviewResponse(parseRelationshipReview(fixture.request), new Set(['B']), 0, 'excluded', '排除同业')
    expect(await sessionsApi.respond('s1', 'i1', response)).toEqual(resumed)
    expect(fetch).toHaveBeenCalledWith('/api/v1/sessions/s1/interactions/i1/respond', expect.objectContaining({
      method: 'POST',
    }))
    expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({ response: fixture.response })
  })
  it('preserves status, detail code and message on Java 422 validation failures', async () => {
    const detail = { code: 'invalid_human_interaction_response', message: 'response.confirmed_data must be an object' }
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ detail }), { status: 422 })))
    const promise = sessionsApi.respond('s1', 'i1', { schema_version: 1, action: 'retry', comment: '' })
    await expect(promise).rejects.toBeInstanceOf(ApiError)
    await expect(promise).rejects.toMatchObject({ status: 422, detail, message: detail.message })
  })
})
