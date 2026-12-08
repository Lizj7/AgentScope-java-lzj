import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { sessionsRetryApi, sessionsRespondApi } from '@/apis/sessionsView'
import { latestStageResults, stageLabel } from '@/utils/display'

const STATUS_LABEL_MAP = {
  queued: '排队中',
  running: '分析中',
  waiting_human: '待确认',
  succeeded: '已完成',
  failed: '执行失败',
  stopped: '已停止',
  cancelled: '已取消'
}

const MAX_RETRY = 2

/**
 * 聊天流子任务卡片交互与状态派生（单一职责）：
 * - 派生任务状态文案、阶段/工具摘要
 * - 管理失败自动/手动重试上限、取消防抖及人工审核提交
 */
export function useAgentTaskCard(props, emit) {
  const busy = ref(false)
  const cancelling = ref(false)
  const error = ref('')
  const reviewError = ref('')
  const retryCountMap = new Map()

  const statusText = computed(() => {
    const st = props.task?.status || 'running'
    if (st === 'queued' && props.queuePosition > 0) {
      return `排队第 ${props.queuePosition} 位`
    }
    return STATUS_LABEL_MAP[st] || st
  })

  const canCancel = computed(() =>
    ['queued', 'running', 'waiting_human'].includes(props.task?.status)
  )

  const stages = computed(() => latestStageResults(props.task?.stageResults ?? []))

  const currentStageText = computed(() => {
    if (!props.task?.currentStage) {
      return ''
    }
    return (
      props.task.stageResults?.find(
        (item) => item.stageCode === props.task.currentStage
      )?.stageName ||
      props.stageNameMap[props.task.currentStage] ||
      stageLabel(props.task.currentStage)
    )
  })

  const latestToolHint = computed(() => {
    const events = props.task?.events ?? []
    for (let i = events.length - 1; i >= 0; i--) {
      const e = events[i]
      if (
        ['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(e.eventType) &&
        e.payloadJson?.tool_name
      ) {
        const name = props.toolNameMap[e.payloadJson.tool_name] || e.payloadJson.tool_name
        return e.eventType === 'TOOL_CALL_START' ? `正在调用 ${name}` : `已完成 ${name}`
      }
    }
    return ''
  })

  const currentCount = computed(() => {
    const id = props.task?.id
    return id ? retryCountMap.get(id) || 0 : 0
  })

  const isLimitReached = computed(() => currentCount.value >= MAX_RETRY)

  async function retry() {
    const id = props.task?.id
    if (!id || isLimitReached.value) {
      return
    }
    busy.value = true
    error.value = ''
    retryCountMap.set(id, currentCount.value + 1)
    try {
      await sessionsRetryApi(id)
      emit('refresh')
    } catch (reason) {
      error.value = reason.message
    } finally {
      busy.value = false
    }
  }

  async function handleReset() {
    const id = props.task?.id
    if (!id) {
      return
    }
    retryCountMap.set(id, 0)
    busy.value = true
    error.value = ''
    try {
      await sessionsRetryApi(id)
      emit('refresh')
    } catch (reason) {
      error.value = reason.message
    } finally {
      busy.value = false
    }
  }

  async function respond(response) {
    busy.value = true
    reviewError.value = ''
    try {
      await sessionsRespondApi({
        sessionId: props.task.id,
        interactionId: props.task.pendingInteraction.id,
        response
      })
      emit('refresh')
    } catch (reason) {
      reviewError.value = `审核提交失败：${reason.message}。已填写内容已保留。`
    } finally {
      busy.value = false
    }
  }

  function handleCancel() {
    if (cancelling.value || !canCancel.value) {
      return
    }
    cancelling.value = true
    emit('cancel', props.task)
    window.setTimeout(() => {
      cancelling.value = false
    }, 1500)
  }

  watch(
    () => props.task?.status,
    (newStatus, oldStatus) => {
      if (newStatus === 'failed' && oldStatus === 'running' && !isLimitReached.value) {
        retry()
      }
    }
  )

  onBeforeUnmount(() => {
    if (props.task?.id) {
      retryCountMap.delete(props.task.id)
    }
  })

  return {
    busy,
    cancelling,
    error,
    reviewError,
    statusText,
    canCancel,
    stages,
    currentStageText,
    latestToolHint,
    handleReset,
    respond,
    handleCancel
  }
}
