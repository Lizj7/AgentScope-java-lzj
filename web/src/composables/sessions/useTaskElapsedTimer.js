import { onUnmounted, ref, watch } from 'vue'

const DONE_STATUSES = ['succeeded', 'failed', 'stopped', 'cancelled', 'interrupted']

function formatElapsed(ms) {
  const totalSec = Math.floor(Math.max(0, ms) / 1000)
  const h = Math.floor(totalSec / 3600)
  const m = Math.floor((totalSec % 3600) / 60)
  const s = totalSec % 60
  const pad = (n) => String(n).padStart(2, '0')
  return h > 0 ? `${pad(h)}h${pad(m)}m${pad(s)}s` : `${pad(m)}m${pad(s)}s`
}

/**
 * 子任务耗时实时计时器（单一职责）：
 * - 运行态每秒刷新已用耗时，终态按 finishedAt 定格，排队态清空
 * - 当任务进入 succeeded/stopped 时触发外部回调刷新名单
 */
export function useTaskElapsedTimer({ taskGetter, onTerminalDone }) {
  const elapsedDisplay = ref('')
  const startTime = ref(null)
  let elapsedTimer = null

  function calcElapsed() {
    return startTime.value ? formatElapsed(Date.now() - startTime.value) : ''
  }

  function startElapsedTimer() {
    if (elapsedTimer) {
      return
    }
    elapsedDisplay.value = calcElapsed()
    elapsedTimer = setInterval(() => {
      elapsedDisplay.value = calcElapsed()
    }, 1000)
  }

  function stopElapsedTimer() {
    if (elapsedTimer) {
      clearInterval(elapsedTimer)
      elapsedTimer = null
    }
  }

  watch(
    taskGetter,
    (newTask, oldTask) => {
      const created =
        newTask?.startedAtStr || newTask?.createdAtStr || newTask?.createdAt
      if (created) {
        const ts = new Date(created).getTime()
        startTime.value = Number.isNaN(ts) ? null : ts
      } else {
        startTime.value = null
      }

      if (DONE_STATUSES.includes(newTask?.status) || newTask?.status === 'queued') {
        if (
          ['succeeded', 'stopped'].includes(newTask?.status) &&
          oldTask?.status &&
          oldTask.status !== newTask.status &&
          onTerminalDone
        ) {
          onTerminalDone()
        }
        const finished = newTask?.finishedAtStr || newTask?.finishedAt
        if (finished && startTime.value && newTask?.status !== 'queued') {
          const endTs = new Date(finished).getTime()
          if (!Number.isNaN(endTs)) {
            elapsedDisplay.value = formatElapsed(endTs - startTime.value)
          }
        } else if (newTask?.status === 'queued') {
          elapsedDisplay.value = ''
        }
        stopElapsedTimer()
      } else {
        startElapsedTimer()
      }
    },
    { immediate: true, deep: true }
  )

  onUnmounted(() => {
    stopElapsedTimer()
  })

  return {
    elapsedDisplay
  }
}
