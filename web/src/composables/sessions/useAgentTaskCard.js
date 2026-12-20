import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { sessionsRetryApi, sessionsRespondApi } from '@/apis/sessionsView'
import { latestStageResults, stageLabel } from '@/utils/display'
import { useTaskElapsedTimer } from './useTaskElapsedTimer'
import {
  extractActiveRunningTool,
  extractAsyncServiceEvents,
  extractRecentToolActions,
  formatShortTime,
  isNearBottom,
  normalizeStageStatus
} from './sessionTaskUtils'
import {
  ACTIVE_TASK_STATUSES,
  WAITING_ASYNC_JOB_STATUS,
  getTaskStatusLabel,
  parseAsyncJobProgress
} from './asyncJobUtils'

const STATUS_LABEL_MAP = {
  queued: '排队中',
  running: '分析中',
  waiting_async_job: '后台处理中',
  waiting_human: '待确认',
  succeeded: '已完成',
  failed: '执行失败',
  stopped: '已停止',
  cancelled: '已取消'
}

const MAX_RETRY = 2

/**
 * 聊天流子任务卡片交互与状态派生（单一职责）：
 * - 派生任务状态文案、中文阶段摘要时间轴与关键工具动作
 * - 管理卡片上方无框进度轨迹的展开/收起及运行中自动滚底
 * - 管理失败自动/手动重试上限、取消防抖及人工审核提交
 */
export function useAgentTaskCard(props, emit) {
  const busy = ref(false)
  const cancelling = ref(false)
  const error = ref('')
  const reviewError = ref('')
  const traceExpanded = ref(false)
  const traceScrollRef = ref(null)
  const tracePinnedToBottom = ref(true)
  const retryCountMap = new Map()

  const { elapsedDisplay } = useTaskElapsedTimer({
    taskGetter: () => props.task
  })

  const effectiveAsyncJob = computed(() => {
    if (props.task?.status !== WAITING_ASYNC_JOB_STATUS) {
      return null
    }
    return props.activeAsyncJob || props.task?.active_async_job || null
  })

  const asyncJobProgress = computed(() =>
    parseAsyncJobProgress(effectiveAsyncJob.value)
  )

  const asyncServiceEvents = computed(() =>
    extractAsyncServiceEvents(props.task, props.toolNameMap, 6)
  )

  const statusText = computed(() =>
    getTaskStatusLabel(
      props.task,
      STATUS_LABEL_MAP,
      props.queuePosition,
      effectiveAsyncJob.value
    )
  )

  const canCancel = computed(() =>
    ACTIVE_TASK_STATUSES.includes(props.task?.status)
  )

  const showHumanReview = computed(
    () =>
      props.task?.status === 'waiting_human' &&
      Boolean(props.task?.pendingInteraction)
  )

  const stages = computed(() => latestStageResults(props.task?.stageResults ?? []))

  const stageSteps = computed(() => {
    const steps = stages.value.map((item) => {
      const isCurrent = item.stageCode === props.task?.currentStage
      const rawStatus = isCurrent ? props.task?.status : item.status
      return {
        code: item.stageCode,
        name:
          props.stageNameMap[item.stageCode] ||
          item.stageName ||
          stageLabel(item.stageCode),
        status: normalizeStageStatus(rawStatus),
        summary: item.summary || '',
        time: formatShortTime(item.createdAtStr)
      }
    })
    if (
      props.task?.currentStage &&
      !steps.some((item) => item.code === props.task.currentStage)
    ) {
      steps.push({
        code: props.task.currentStage,
        name:
          props.stageNameMap[props.task.currentStage] ||
          stageLabel(props.task.currentStage),
        status: normalizeStageStatus(props.task.status),
        summary: '',
        time: ''
      })
    }
    return steps
  })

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

  const activeRunningTool = computed(() =>
    extractActiveRunningTool(props.task, props.toolNameMap)
  )

  const recentToolActions = computed(() =>
    extractRecentToolActions(props.task, props.toolNameMap, 6)
  )

  const hasTracePanel = computed(
    () =>
      !['queued', 'cancelled'].includes(props.task?.status) &&
      (props.task?.status === 'running' ||
        props.task?.status === WAITING_ASYNC_JOB_STATUS ||
        stageSteps.value.length > 0 ||
        recentToolActions.value.length > 0 ||
        asyncServiceEvents.value.length > 0)
  )

  const traceSummaryText = computed(() => {
    const status = props.task?.status
    if (status === 'running') {
      if (currentStageText.value && activeRunningTool.value) {
        return `正在推进「${currentStageText.value}」· 调用 ${activeRunningTool.value}`
      }
      if (currentStageText.value) {
        return `正在推进「${currentStageText.value}」· 深度分析中…`
      }
      if (activeRunningTool.value) {
        return `正在调用 ${activeRunningTool.value}…`
      }
      return '子智能体正在初始化分析…'
    }
    if (status === WAITING_ASYNC_JOB_STATUS) {
      const parts = [statusText.value]
      if (asyncJobProgress.value?.stageText) {
        parts.push(asyncJobProgress.value.stageText)
      }
      if (asyncJobProgress.value?.countText) {
        parts.push(`进度 ${asyncJobProgress.value.countText}`)
      }
      return parts.length > 1
        ? parts.join(' · ')
        : `${statusText.value}，等待后台服务返回…`
    }
    if (status === 'succeeded') {
      const count = stageSteps.value.length || stages.value.length
      return count > 0 ? `已完成 ${count} 个分析阶段` : '分析任务已完成'
    }
    if (status === 'waiting_human') {
      return `等待人工确认「${currentStageText.value || '排查范围'}」`
    }
    const count = stageSteps.value.length
    return count > 0 ? `已执行 ${count} 个阶段` : '执行过程记录'
  })

  async function scrollTraceToBottom() {
    await nextTick()
    if (traceScrollRef.value) {
      traceScrollRef.value.scrollTop = traceScrollRef.value.scrollHeight
    }
  }

  function onTraceScroll() {
    tracePinnedToBottom.value = isNearBottom(traceScrollRef.value)
  }

  function toggleTrace() {
    traceExpanded.value = !traceExpanded.value
    if (traceExpanded.value) {
      tracePinnedToBottom.value = true
      scrollTraceToBottom()
    }
  }

  const traceScrollSignature = computed(() => {
    const list = stageSteps.value
    const last = list[list.length - 1]
    return `${list.length}:${last?.status || ''}:${last?.summary?.length || 0}:${recentToolActions.value.length}:${activeRunningTool.value}:${asyncServiceEvents.value.length}:${asyncJobProgress.value?.countText || ''}`
  })

  watch(traceScrollSignature, async () => {
    if (
      traceExpanded.value &&
      ['running', WAITING_ASYNC_JOB_STATUS].includes(props.task?.status) &&
      tracePinnedToBottom.value
    ) {
      await scrollTraceToBottom()
    }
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
    effectiveAsyncJob,
    asyncJobProgress,
    asyncServiceEvents,
    canCancel,
    showHumanReview,
    stages,
    stageSteps,
    elapsedDisplay,
    currentStageText,
    activeRunningTool,
    recentToolActions,
    hasTracePanel,
    traceSummaryText,
    traceExpanded,
    traceScrollRef,
    toggleTrace,
    onTraceScroll,
    handleReset,
    respond,
    handleCancel
  }
}
