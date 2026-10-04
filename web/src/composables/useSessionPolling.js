import { onScopeDispose, ref, watch } from 'vue'
import { sessionsApi } from '../api/modules/sessions'
export function useSessionPolling(session, onUpdate) {
  const error = ref('')
  let timer
  let controller
  let generation = 0
  function stop() {
    generation += 1
    if (timer !== undefined)
      window.clearTimeout(timer)
    timer = undefined
    controller?.abort()
    controller = undefined
  }
  function isCurrent(id, currentGeneration) {
    return currentGeneration === generation && session.value?.id === id
  }
  function schedule(id, delay, currentGeneration) {
    // onUpdate can stop polling or change the selection before the next timer is queued.
    if (!isCurrent(id, currentGeneration))
      return
    timer = window.setTimeout(() => void poll(id, currentGeneration), delay)
  }
  async function poll(id, currentGeneration) {
    if (!isCurrent(id, currentGeneration))
      return
    controller?.abort()
    const requestController = new AbortController()
    controller = requestController
    try {
      const next = await sessionsApi.get(id, requestController.signal)
      if (!isCurrent(id, currentGeneration))
        return
      error.value = ''
      onUpdate(next)
      if (next.status === 'running')
        schedule(id, 500, currentGeneration)
    }
    catch (reason) {
      if (requestController.signal.aborted || currentGeneration !== generation)
        return
      error.value = reason.message
      schedule(id, 2_000, currentGeneration)
    }
  }
  watch([() => session.value?.id, () => session.value?.status], ([id, status], [previousId]) => {
    stop()
    error.value = ''
    if (id && (id !== previousId || status === 'running')) {
      const currentGeneration = generation
      schedule(id, 0, currentGeneration)
    }
  }, { immediate: true })
  onScopeDispose(stop)
  return { pollingError: error, stopPolling: stop }
}
