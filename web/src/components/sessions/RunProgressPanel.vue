<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { stageLabel } from '../../utils/display'
const props = defineProps({ events: { type: Array, default: () => [] }, running: Boolean, currentStage: { type: [String, null], default: null }, finalTexts: { type: Array, default: () => [] } })
const viewport = ref(null)
const followOutput = ref(true)
const entries = computed(() => {
  const result = []
  const blocks = new Map()
  const tools = new Map()
  for (const event of props.events) {
    const payload = event.payload_json ?? {}
    if (event.event_type === 'TEXT_BLOCK_DELTA') {
      const key = `${event.run_id}:${payload.reply_id}:${payload.block_id}`
      if (!blocks.has(key)) {
        const entry = { id: event.id, kind: 'text', text: '' }
        blocks.set(key, entry)
        result.push(entry)
      }
      blocks.get(key).text += payload.text ?? ''
    }
    else if (['TOOL_CALL_START', 'TOOL_CALL_DELTA', 'TOOL_RESULT_TEXT_DELTA', 'TOOL_RESULT_DATA_DELTA', 'TOOL_RESULT_END'].includes(event.event_type)) {
      const key = `${event.run_id}:${payload.tool_call_id}`
      if (!tools.has(key)) {
        const entry = { id: event.id, kind: 'tool', name: payload.tool_name, callId: payload.tool_call_id, state: 'RUNNING', arguments: '', output: '', data: [] }
        tools.set(key, entry)
        result.push(entry)
      }
      const tool = tools.get(key)
      if (event.event_type === 'TOOL_CALL_DELTA') tool.arguments += payload.delta ?? ''
      if (event.event_type === 'TOOL_RESULT_TEXT_DELTA') tool.output += payload.delta ?? ''
      if (event.event_type === 'TOOL_RESULT_DATA_DELTA') tool.data.push(payload.data)
      if (event.event_type === 'TOOL_RESULT_END')
        tools.get(key).state = payload.state
    }
  }
  // Match whole responses, never keywords: intermediate reasoning must remain available.
  const finalTexts = [...props.finalTexts, ...props.events.filter(event => event.event_type === 'FINAL_MESSAGE').map(event => event.payload_json?.text)].filter(Boolean).map(text => text.trim())
  return result.filter(entry => entry.kind !== 'text' || !finalTexts.includes(entry.text.trim()))
})
function onScroll() {
  const element = viewport.value
  followOutput.value = element.scrollHeight - element.scrollTop - element.clientHeight < 48
}
watch(() => [props.events.length, props.running], async () => {
  await nextTick()
  if (followOutput.value && viewport.value)
    viewport.value.scrollTop = viewport.value.scrollHeight
}, { immediate: true })
function formatDetail(value) {
  try { return JSON.stringify(JSON.parse(value), null, 2) }
  catch { return value }
}
const toolState = (state) => ({ RUNNING: props.running ? '执行中' : '已结束', SUCCESS: '已完成', ERROR: '执行失败', INTERRUPTED: '已中断', DENIED: '未执行' })[state] ?? state
</script>

<template>
  <section v-if="running || entries.length" class="run-progress" aria-label="分析进展" :aria-busy="running">
    <div class="progress-heading"><h3>分析进展</h3><span v-if="running" class="live-indicator"><i />正在分析 · {{ stageLabel(currentStage) }}</span><span v-else>本轮执行记录</span></div>
    <div ref="viewport" class="progress-viewport" @scroll="onScroll">
      <article v-for="entry in entries" :key="entry.id" :class="['progress-entry', entry.kind]">
        <MarkdownContent v-if="entry.kind === 'text'" :content="entry.text" />
        <details v-else class="tool-details">
          <summary><span>{{ entry.name }}</span><small :class="entry.state">{{ toolState(entry.state) }}</small></summary>
          <div class="tool-detail-body">
            <p>调用 ID：{{ entry.callId }}</p>
            <strong>调用参数</strong><pre v-if="entry.arguments">{{ formatDetail(entry.arguments) }}</pre><p v-else>此执行记录未保存调用参数。</p>
            <strong>工具返回</strong><pre v-if="entry.output">{{ formatDetail(entry.output) }}</pre><pre v-if="entry.data.length">{{ JSON.stringify(entry.data, null, 2) }}</pre><p v-if="!entry.output && !entry.data.length">{{ running && entry.state === 'RUNNING' ? '等待工具返回…' : '此执行记录未保存工具返回内容。' }}</p>
          </div>
        </details>
      </article>
      <div v-if="running" class="stream-wait"><span class="stream-dots"><i /><i /><i /></span>{{ entries.length ? '分析进行中，等待下一段输出…' : '正在准备分析，等待模型输出…' }}</div>
    </div>
  </section>
</template>
