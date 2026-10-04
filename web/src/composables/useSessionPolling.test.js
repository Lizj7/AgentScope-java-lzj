import { effectScope, nextTick, ref } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { sessionsApi } from '../api/modules/sessions'
import { useSessionPolling } from './useSessionPolling'
afterEach(() => { vi.restoreAllMocks(); vi.useRealTimers() })
describe('session progress polling', () => {
  it('starts again after review and fetches partial output until completion', async () => {
    vi.useFakeTimers()
    const session = ref({ id: 's1', status: 'waiting_human' })
    const get = vi.spyOn(sessionsApi, 'get')
      .mockResolvedValueOnce(session.value)
      .mockResolvedValueOnce({ id: 's1', status: 'running', events: [{ id: 'partial' }] })
      .mockResolvedValue({ id: 's1', status: 'succeeded', events: [{ id: 'complete' }] })
    const scope = effectScope()
    scope.run(() => useSessionPolling(session, (value) => { session.value = value }))
    await vi.advanceTimersByTimeAsync(0)
    session.value = { ...session.value, status: 'running' }
    await nextTick()
    await vi.advanceTimersByTimeAsync(0)
    expect(session.value.events[0].id).toBe('partial')
    await vi.advanceTimersByTimeAsync(499)
    expect(get).toHaveBeenCalledTimes(2)
    await vi.advanceTimersByTimeAsync(1)
    expect(session.value.status).toBe('succeeded')
    await vi.advanceTimersByTimeAsync(0)
    const calls = get.mock.calls.length
    await vi.advanceTimersByTimeAsync(2000)
    expect(get).toHaveBeenCalledTimes(calls)
    scope.stop()
  })
  it('aborts a previous selection and ignores its late response', async () => {
    vi.useFakeTimers()
    const session = ref({ id: 's1', status: 'running' })
    let resolveOld
    const get = vi.spyOn(sessionsApi, 'get')
      .mockImplementationOnce(() => new Promise((resolve) => { resolveOld = resolve }))
      .mockResolvedValue({ id: 's2', status: 'succeeded' })
    const scope = effectScope()
    scope.run(() => useSessionPolling(session, (value) => { session.value = value }))
    await vi.advanceTimersByTimeAsync(0)
    const oldSignal = get.mock.calls[0][1]
    session.value = { id: 's2', status: 'succeeded' }
    await nextTick()
    await vi.advanceTimersByTimeAsync(0)
    expect(oldSignal.aborted).toBe(true)
    resolveOld({ id: 's1', status: 'succeeded' })
    await nextTick()
    expect(session.value.id).toBe('s2')
    scope.stop()
  })
  it('does not queue another request when onUpdate explicitly stops polling', async () => {
    vi.useFakeTimers()
    const session = ref({ id: 's1', status: 'running' })
    const get = vi.spyOn(sessionsApi, 'get').mockResolvedValue(session.value)
    const scope = effectScope()
    let stopPolling
    scope.run(() => {
      ({ stopPolling } = useSessionPolling(session, () => stopPolling()))
    })
    await vi.advanceTimersByTimeAsync(0)
    await vi.advanceTimersByTimeAsync(2000)
    expect(get).toHaveBeenCalledTimes(1)
    expect(vi.getTimerCount()).toBe(0)
    scope.stop()
  })
  it('does not queue another request when the update callback disposes its scope', async () => {
    vi.useFakeTimers()
    const session = ref({ id: 's1', status: 'running' })
    const get = vi.spyOn(sessionsApi, 'get').mockResolvedValue(session.value)
    const scope = effectScope()
    scope.run(() => useSessionPolling(session, () => scope.stop()))
    await vi.advanceTimersByTimeAsync(0)
    await vi.advanceTimersByTimeAsync(2000)
    expect(get).toHaveBeenCalledTimes(1)
    expect(vi.getTimerCount()).toBe(0)
  })

})
