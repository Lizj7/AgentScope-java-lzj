<script setup>
import { computed, ref, watch } from 'vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { formatTime, latestStageResults, stageLabel } from '../../utils/display'
const props = defineProps({ items: { type: Array, required: true }, currentStage: { type: [String, null], required: true }, running: { type: Boolean, required: true }, compact: Boolean })
const latest = computed(() => latestStageResults(props.items))
const expanded = ref(new Set())
watch(() => latest.value.at(-1)?.id, (id) => {
  if (id)
    expanded.value = new Set(props.compact ? [] : [id])
}, { immediate: true })
function toggle(id) {
  const next = new Set(expanded.value)
  if (next.has(id))
    next.delete(id)
  else
    next.add(id)
  expanded.value = next
}
</script>

<template>
  <section class="stage-results">
    <div class="stage-toolbar"><h3>阶段产物</h3><div><button type="button" @click="expanded = new Set(latest.map((item) => item.id))">全部展开</button><button type="button" @click="expanded = new Set()">全部收起</button></div></div>
    <div v-if="running" class="analyzing">正在分析 {{ stageLabel(currentStage) }}…</div>
    <div class="stage-timeline">
      <article v-for="(item, index) in latest" :key="item.id" class="stage-result" :class="item.status">
        <button type="button" class="stage-result-head" :aria-expanded="expanded.has(item.id)" @click="toggle(item.id)"><span class="stage-dot" /><span><small>{{ item.stage_code }}</small><strong><template v-if="compact">{{ String(index + 1).padStart(2, '0') }} · </template>{{ item.stage_name || stageLabel(item.stage_code) }}</strong></span><span class="stage-summary">{{ item.summary }}</span><span v-if="compact" class="task-state" :class="item.status">{{ ({ succeeded: '已完成', failed: '执行失败', running: '分析中' })[item.status] || item.status }}</span><time v-else>{{ formatTime(item.created_at) }}</time><b>{{ compact ? (expanded.has(item.id) ? '收起' : '展开') : (expanded.has(item.id) ? '−' : '+') }}</b></button>
        <p v-if="compact && item.summary && !expanded.has(item.id)" class="stage-summary-preview"><strong>摘要：</strong>{{ item.summary }}</p>
        <div v-if="expanded.has(item.id)" class="stage-result-body"><MarkdownContent :content="item.content_markdown" /><details><summary>查看结构化数据</summary><pre>{{ JSON.stringify(item.data_json, null, 2) }}</pre></details></div>
      </article>
    </div>
  </section>
</template>
