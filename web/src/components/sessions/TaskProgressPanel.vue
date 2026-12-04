<script setup>
import { computed } from 'vue'
import UiIcon from '../common/UiIcon.vue'
import { formatTime, latestStageResults, stageLabel } from '../../utils/display'
const props = defineProps({ task: { type: Object, required: true } })
const labels = { succeeded: '已完成', running: '分析中', waiting_human: '待确认', failed: '执行失败', pending: '等待执行', interrupted: '已中断' }
const stages = computed(() => {
  const results = latestStageResults(props.task.stage_results ?? []).map(item => ({
    code: item.stage_code, name: item.stage_name || stageLabel(item.stage_code),
    status: item.stage_code === props.task.current_stage ? props.task.status : item.status,
    summary: item.summary, time: item.created_at,
  }))
  // Show only stages observed in saved results and the current execution; SKILL owns the workflow.
  if (props.task.current_stage && !results.some(item => item.code === props.task.current_stage)) {
    results.push({ code: props.task.current_stage, name: stageLabel(props.task.current_stage), status: props.task.status })
  }
  return results
})
const tools = computed(() => {
  const calls = new Map()
  for (const event of props.task.events ?? []) {
    const payload = event.payload_json ?? {}
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event.event_type)) continue
    const key = `${event.run_id}:${payload.tool_call_id}`
    const call = calls.get(key) || { name: payload.tool_name || '工具调用', state: 'RUNNING' }
    if (payload.tool_name) call.name = payload.tool_name
    if (event.event_type === 'TOOL_RESULT_END') call.state = payload.state
    calls.set(key, call)
  }
  return [...calls.values()].slice(-8)
})
const toolLabel = state => ({ SUCCESS: '已完成', ERROR: '执行失败', INTERRUPTED: '已中断', DENIED: '未执行', RUNNING: props.task.status === 'running' ? '执行中' : '未记录完成结果' })[state] || state
</script>

<template>
  <aside class="task-progress-panel" aria-label="任务进程">
    <div class="task-progress-title">任务进程<span>{{ labels[task.status] || task.status }}</span></div>
    <div class="task-progress-scroll">
      <p v-if="!stages.length" class="empty compact">{{ task.status === 'running' ? '正在准备分析…' : '尚无阶段执行记录' }}</p>
      <article v-for="stage in stages" :key="stage.code" class="task-progress-stage" :class="stage.status">
        <header><UiIcon name="spark" /><strong>{{ stage.name }}</strong><span>{{ labels[stage.status] || stage.status }}</span></header>
        <time v-if="stage.time">记录时间：{{ formatTime(stage.time) }}</time>
        <div class="task-progress-node"><i /><div><p>{{ stage.summary || (stage.status === 'waiting_human' ? '等待人工确认后继续分析' : stage.status === 'running' ? '正在执行当前阶段' : labels[stage.status] || stage.status) }}</p><small v-if="stage.status === 'waiting_human'">请在左侧确认排查范围</small></div></div>
      </article>
      <article v-if="tools.length" class="task-progress-stage task-tool-log">
        <header><UiIcon name="settings" /><strong>最近工具执行</strong></header>
        <div v-for="(tool, index) in tools" :key="index" class="task-progress-node"><i :class="tool.state" /><div><p>{{ tool.name }}</p><small>{{ toolLabel(tool.state) }}</small></div></div>
      </article>
    </div>
  </aside>
</template>
