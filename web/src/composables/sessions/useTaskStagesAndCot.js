import { computed, nextTick, ref, watch } from 'vue'
import { latestStageResults, stageLabel } from '@/utils/display'
import {
  extractActiveRunningTool,
  extractAsyncServiceEvents,
  extractCotTextBlocks,
  extractLatestCotPreview,
  isNearBottom,
  normalizeStageStatus
} from './sessionTaskUtils'
import {
  ACTIVE_TASK_STATUSES,
  WAITING_ASYNC_JOB_STATUS,
  getTaskStatusLabel,
  parseAsyncJobProgress
} from './asyncJobUtils'

const TASK_STATUS_LABELS = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
  waiting_async_job: '后台处理中',
  waiting_human: '待确认',
  failed: '执行失败',
  pending: '等待执行',
  interrupted: '已中断',
  stopped: '已暂停',
  cancelled: '已取消',
  completed: '已完成',
  success: '已完成'
}

/**
 * 子任务执行阶段与 CoT 思考文本聚合（单一职责）：
 * - 计算阶段列表、排队位次与可取消态，并归一化已完成阶段状态
 * - 聚合 THINKING_BLOCK_DELTA / TEXT_BLOCK_DELTA 关键思考块并智能自动滚底
 * - 提取当前运行中工具名称与标题栏实时加载状态文案
 */
export function useTaskStagesAndCot(props) {
  const stagesExpanded = ref(true)
  // 模型思考过程默认收起，按需点击展开
  const cotExpanded = ref(false)
  const stagesScrollRef = ref(null)
  const cotScrollRef = ref(null)
  const stagesPinnedToBottom = ref(true)
  const cotPinnedToBottom = ref(true)

  const currentQueuePos = computed(
    () => props.taskMetaMap?.[props.task?.id]?.queuePosition || 0
  )
  const effectiveAsyncJob = computed(() => {
    if (props.task?.status !== WAITING_ASYNC_JOB_STATUS) {
      return null
    }
    return (
      props.activeAsyncJob ||
      props.taskMetaMap?.[props.task?.id]?.activeAsyncJob ||
      props.task?.active_async_job ||
      null
    )
  })
  const asyncJobProgress = computed(() =>
    parseAsyncJobProgress(effectiveAsyncJob.value)
  )
  const asyncServiceEvents = computed(() =>
    extractAsyncServiceEvents(props.task, props.toolNameMap, 10)
  )
  const statusText = computed(() =>
    getTaskStatusLabel(
      props.task,
      TASK_STATUS_LABELS,
      currentQueuePos.value,
      effectiveAsyncJob.value
    )
  )
  const canCancelActive = computed(() =>
    ACTIVE_TASK_STATUSES.includes(props.task?.status)
  )

  const stages = computed(() => {
    const results = latestStageResults(props.task?.stageResults ?? []).map((item) => {
      const isCurrent = item.stageCode === props.task?.currentStage
      const rawStatus = isCurrent ? props.task?.status : item.status
      return {
        code: item.stageCode,
        name:
          props.stageNameMap?.[item.stageCode] ||
          item.stageName ||
          stageLabel(item.stageCode),
        status: normalizeStageStatus(rawStatus),
        summary: item.summary,
        time: item.createdAtStr,
        runId: item.runId
      }
    })
    if (
      props.task?.currentStage &&
      !results.some((item) => item.code === props.task?.currentStage)
    ) {
      results.push({
        code: props.task?.currentStage,
        name:
          props.stageNameMap?.[props.task?.currentStage] ||
          stageLabel(props.task?.currentStage),
        status: normalizeStageStatus(props.task?.status)
      })
    }
    return results
  })

  const cotTextBlocks = computed(() => extractCotTextBlocks(props.task))

  const activeRunningTool = computed(() =>
    extractActiveRunningTool(props.task, props.toolNameMap)
  )

  const cotLiveStatusText = computed(() => {
    if (props.task?.status !== 'running') {
      return ''
    }
    if (activeRunningTool.value) {
      return `正在执行：${activeRunningTool.value}…`
    }
    const latestBlock = cotTextBlocks.value[cotTextBlocks.value.length - 1]
    if (latestBlock?.isThinking) {
      return '模型正在深度推理…'
    }
    return '模型正在思考分析中…'
  })

  const cotPreviewText = computed(() =>
    extractLatestCotPreview(
      cotTextBlocks.value,
      cotLiveStatusText.value,
      props.task?.status === 'running'
    )
  )

  function onStagesScroll() {
    stagesPinnedToBottom.value = isNearBottom(stagesScrollRef.value)
  }

  function onCotScroll() {
    cotPinnedToBottom.value = isNearBottom(cotScrollRef.value)
  }

  async function scrollStagesToBottom() {
    await nextTick()
    if (stagesScrollRef.value) {
      stagesScrollRef.value.scrollTop = stagesScrollRef.value.scrollHeight
    }
  }

  async function scrollCotToBottom() {
    await nextTick()
    if (cotScrollRef.value) {
      cotScrollRef.value.scrollTop = cotScrollRef.value.scrollHeight
    }
  }

  function toggleCot() {
    cotExpanded.value = !cotExpanded.value
    if (cotExpanded.value) {
      cotPinnedToBottom.value = true
      scrollCotToBottom()
    }
  }

  const stagesScrollSignature = computed(() => {
    const list = stages.value
    const last = list[list.length - 1]
    return `${list.length}:${props.task?.currentStage || ''}:${last?.status || ''}:${last?.summary?.length || 0}:${asyncServiceEvents.value.length}:${asyncJobProgress.value?.countText || ''}`
  })

  const cotScrollSignature = computed(() => {
    const list = cotTextBlocks.value
    const last = list[list.length - 1]
    return `${list.length}:${last?.text?.length || 0}`
  })

  watch(
    () => props.task?.id,
    async () => {
      // 切换任务时强制重置思考过程为收起状态，避免跨任务铺满推理流
      cotExpanded.value = false
      stagesPinnedToBottom.value = true
      cotPinnedToBottom.value = true
      if (stagesExpanded.value) {
        await scrollStagesToBottom()
      }
    },
    { immediate: true }
  )

  watch(stagesScrollSignature, async () => {
    if (stagesExpanded.value && stagesPinnedToBottom.value) {
      await scrollStagesToBottom()
    }
  })

  watch(cotScrollSignature, async () => {
    if (props.task?.status === 'running' && cotExpanded.value && cotPinnedToBottom.value) {
      await scrollCotToBottom()
    }
  })

  return {
    labels: TASK_STATUS_LABELS,
    statusText,
    effectiveAsyncJob,
    asyncJobProgress,
    asyncServiceEvents,
    stagesExpanded,
    cotExpanded,
    stagesScrollRef,
    cotScrollRef,
    onStagesScroll,
    onCotScroll,
    currentQueuePos,
    canCancelActive,
    stages,
    cotTextBlocks,
    activeRunningTool,
    cotLiveStatusText,
    cotPreviewText,
    toggleCot
  }
}
