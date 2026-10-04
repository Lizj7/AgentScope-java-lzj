<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { stageLabel } from '../../utils/display'
const props = defineProps({ events: { type: Array, default: () => [] }, running: Boolean, currentStage: { type: [String, null], default: null } })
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
    else if (event.event_type === 'TOOL_CALL_START' || event.event_type === 'TOOL_RESULT_END') {
      const key = `${event.run_id}:${payload.tool_call_id}`
      if (!tools.has(key)) {
        const entry = { id: event.id, kind: 'tool', name: payload.tool_name, state: 'RUNNING' }
        tools.set(key, entry)
        result.push(entry)
      }
      if (event.event_type === 'TOOL_RESULT_END')
        tools.get(key).state = payload.state
    }
  }
  return result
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
const toolState = (state) => ({ RUNNING: props.running ? '执行中' : '已结束', SUCCESS: '已完成', ERROR: '执行失败', INTERRUPTED: '已中断', DENIED: '未执行' })[state] ?? state
</script>

<template>
  <section v-if="running || entries.length" class="run-progress" aria-label="分析进展" :aria-busy="running">
    <div class="progress-heading"><h3>分析进展</h3><span v-if="running" class="live-indicator"><i />正在分析 · {{ stageLabel(currentStage) }}</span><span v-else>本轮执行记录</span></div>
    <div ref="viewport" class="progress-viewport" @scroll="onScroll">
      <article v-for="entry in entries" :key="entry.id" :class="['progress-entry', entry.kind]">
        <MarkdownContent v-if="entry.kind === 'text'" :content="entry.text" />
        <template v-else><span>{{ entry.name }}</span><small :class="entry.state">{{ toolState(entry.state) }}</small></template>
      </article>
      <div v-if="running" class="stream-wait"><span class="stream-dots"><i /><i /><i /></span>{{ entries.length ? '分析进行中，等待下一段输出…' : '正在准备分析，等待模型输出…' }}</div>
    </div>
  </section>
</template>
