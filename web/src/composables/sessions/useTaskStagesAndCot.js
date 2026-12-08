import { computed, nextTick, ref, watch } from 'vue'
import { latestStageResults, stageLabel } from '@/utils/display'

const TASK_STATUS_LABELS = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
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
 * - 计算阶段列表、排队位次与可取消态
 * - 聚合 THINKING_BLOCK_DELTA / TEXT_BLOCK_DELTA 关键思考块并自动滚底
 * - 提取当前运行中工具名称作为单行实时提示
 */
export function useTaskStagesAndCot(props) {
  const stagesExpanded = ref(true)
  const cotExpanded = ref(true)
  const cotScrollRef = ref(null)

  const currentQueuePos = computed(
    () => props.taskMetaMap?.[props.task?.id]?.queuePosition || 0
  )
  const canCancelActive = computed(() =>
    ['queued', 'running', 'waiting_human'].includes(props.task?.status)
  )

  const stages = computed(() => {
    const results = latestStageResults(props.task.stageResults ?? []).map((item) => ({
      code: item.stageCode,
      name:
        props.stageNameMap[item.stageCode] ||
        item.stageName ||
        stageLabel(item.stageCode),
      status:
        item.stageCode === props.task.currentStage ? props.task.status : item.status,
      summary: item.summary,
      time: item.createdAtStr,
      runId: item.runId
    }))
    if (
      props.task.currentStage &&
      !results.some((item) => item.code === props.task.currentStage)
    ) {
      results.push({
        code: props.task.currentStage,
        name:
          props.stageNameMap[props.task.currentStage] ||
          stageLabel(props.task.currentStage),
        status: props.task.status
      })
    }
    return results
  })

  const cotTextBlocks = computed(() => {
    const result = []
    const textBlocks = new Map()
    const outputTrimmed = (props.task?.outputText || '').trim()

    for (const event of props.task?.events ?? []) {
      if (!['THINKING_BLOCK_DELTA', 'TEXT_BLOCK_DELTA'].includes(event?.eventType)) {
        continue
      }
      const payload = event.payloadJson ?? {}
      const chunk = payload.text ?? ''
      if (!chunk) {
        continue
      }
      const key = `${event.eventType}:${event.runId}:${payload.reply_id}:${payload.block_id}`
      if (!textBlocks.has(key)) {
        const entry = {
          id: event.id || key,
          isThinking: event.eventType === 'THINKING_BLOCK_DELTA',
          text: chunk,
          time: event.createdAtStr || ''
        }
        textBlocks.set(key, entry)
        result.push(entry)
      } else {
        textBlocks.get(key).text += chunk
      }
    }

    return result.filter((item) => {
      const clean = item.text.trim()
      return clean.length >= 4 && (!outputTrimmed || clean !== outputTrimmed)
    })
  })

  const activeRunningTool = computed(() => {
    if (props.task?.status !== 'running') {
      return ''
    }
    const states = new Map()
    for (const event of props.task?.events ?? []) {
      if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event?.eventType)) {
        continue
      }
      const payload = event.payloadJson ?? {}
      const key = `${event.runId}:${payload.tool_call_id}`
      const name = props.toolNameMap[payload.tool_name] || payload.tool_name || ''
      if (event.eventType === 'TOOL_CALL_START' && name) {
        states.set(key, { name, running: true })
      } else if (event.eventType === 'TOOL_RESULT_END' && states.has(key)) {
        states.get(key).running = false
      }
    }
    for (const item of [...states.values()].reverse()) {
      if (item.running) {
        return item.name
      }
    }
    return ''
  })

  watch(
    () => cotTextBlocks.value.length,
    async () => {
      if (props.task?.status === 'running' && cotExpanded.value) {
        await nextTick()
        if (cotScrollRef.value) {
          cotScrollRef.value.scrollTop = cotScrollRef.value.scrollHeight
        }
      }
    }
  )

  return {
    labels: TASK_STATUS_LABELS,
    stagesExpanded,
    cotExpanded,
    cotScrollRef,
    currentQueuePos,
    canCancelActive,
    stages,
    cotTextBlocks,
    activeRunningTool
  }
}
