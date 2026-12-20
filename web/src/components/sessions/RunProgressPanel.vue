<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { stageLabel } from '@/utils/display'
import { formatAsyncServiceEvent } from '@/composables/sessions/asyncJobUtils'
import { SuccessFilled, MoreFilled, CircleCloseFilled, WarnTriangleFilled } from "@element-plus/icons-vue";
import { ElMessage } from 'element-plus';
const props = defineProps(
  { 
    events: { 
    type: Array, default: () => [] 
  }, 
  running: Boolean, 
  currentStage: { 
    type: [String, null], 
    default: null 
  }, 
  finalTexts: { 
    type: Array, 
    default: () => [] 
  },
  toolNameMap: {
    type: Object,
      default: () => ({})
  },
  stageNameMap: {
    type: Object,
      default: () => ({})
  }
})
const viewport = ref(null)
const followOutput = ref(true)
const entries = computed(() => {
  const result = []
  const blocks = new Map()
  const tools = new Map()
  for (const event of props.events) {
    const payload = event.payloadJson ?? {}
    if (event.eventType === 'TEXT_BLOCK_DELTA') {
      const key = `${event.runId}:${payload.reply_id}:${payload.block_id}`
      if (!blocks.has(key)) {
        const entry = { id: event.id, kind: 'text', text: '' }
        blocks.set(key, entry)
        const currentText = payload.text ?? ''
        const isValidContent = currentText.trim().length > 0
        
        if (isValidContent) {
          result.push(entry)
        }
        entry.text += currentText
      }else{
        const entry = blocks.get(key)
        const currentText = payload.text ?? ''
        entry.text += currentText
      }
      // blocks.get(key).text += payload.text ?? ''
    } else if (['TOOL_CALL_START', 'TOOL_CALL_DELTA', 'TOOL_RESULT_TEXT_DELTA', 'TOOL_RESULT_DATA_DELTA', 'TOOL_RESULT_END'].includes(event.eventType)) {
      const key = `${event.runId}:${payload.tool_call_id}`
      if (!tools.has(key)) {
        const entry = { id: event.id, kind: 'tool', name: payload.tool_name, callId: payload.tool_call_id, state: 'RUNNING', arguments: '', output: '', data: [] }
        tools.set(key, entry)
        result.push(entry)
      }
      const tool = tools.get(key)
      if (event.eventType === 'TOOL_CALL_DELTA') {
      tool.arguments += payload.delta ?? ''
      }
            if (event.eventType === 'TOOL_RESULT_TEXT_DELTA') {
      tool.output += payload.delta ?? ''
      }
            if (event.eventType === 'TOOL_RESULT_DATA_DELTA') {
      tool.data.push(payload.data)
      }
            if (event.eventType === 'TOOL_RESULT_END') {
      tools.get(key).state = payload.state
      }
    } else if (typeof event.eventType === 'string' && event.eventType.startsWith('ASYNC_SERVICE_')) {
      const asyncEntry = formatAsyncServiceEvent(event, props.toolNameMap)
      if (asyncEntry) {
        result.push({
          id: asyncEntry.id,
          kind: 'async_event',
          eventType: asyncEntry.eventType,
          title: asyncEntry.title,
          detail: asyncEntry.detail,
          isError: asyncEntry.isError,
          isCompleted: asyncEntry.isCompleted,
          time: asyncEntry.time
        })
      }
    }
  }
  // Match whole responses, never keywords: intermediate reasoning must remain available.
  const finalTexts = [...props.finalTexts, ...props.events.filter(event => event.eventType === 'FINAL_MESSAGE').map(event => event.payloadJson?.text)].filter(Boolean).map(text => text.trim())
  return result.filter(entry => entry.kind !== 'text' || !finalTexts.includes(entry.text.trim()))
})
function onScroll() {
  const element = viewport.value
  followOutput.value = element.scrollHeight - element.scrollTop - element.clientHeight < 48
}
watch(() => [props.events.length, props.running], async () => {
  await nextTick()
  if (followOutput.value && viewport.value) {
    viewport.value.scrollTop = viewport.value.scrollHeight
  }
}, { immediate: true })
function formatDetail(value) {
  try {
    return JSON.stringify(JSON.parse(value), null, 2) 
  } catch {
    return value 
  }
}
const toolState = (state) => ({ RUNNING: props.running ? '执行中' : '已结束', SUCCESS: '已完成', ERROR: '执行失败', INTERRUPTED: '已中断', DENIED: '未执行' })[state] ?? state
const getStateIcon = (state) => {
  if (state === 'RUNNING') {
    return props.running ? MoreFilled : SuccessFilled; 
  }
  switch (state) {
    case 'SUCCESS':
      return SuccessFilled;
    case 'ERROR':
      return CircleCloseFilled;
    case 'INTERRUPTED':
    case 'DENIED':
      return WarnTriangleFilled; 
    default:
      return MoreFilled;
  }
};
const getStateColor = (state) => {
  if (state === 'RUNNING') {
    if (props.running) {
      return '#31B6AF'; 
    } 
      return '#31B6AF'; 
  }
  const colors = {
    SUCCESS: '#31B6AF',    
    ERROR: '#FF5454',      
    INTERRUPTED: '#909399',
    DENIED: '#909399'     
  };
  if (colors[state]) {
    return colors[state];
  }
  return '#445C86';
};
const copyContent = async () => {
  // 
  const lines = entries.value.map(entry => {
    if (entry.kind === 'text') {
      // 
      return entry.text.replace(/^[\r\n]+|[\r\n]+$/g, '').trim();
    }
    if (entry.kind === 'async_event') {
      return entry.detail ? `${entry.title}：${entry.detail}` : entry.title;
    }
    return props.toolNameMap[entry.name] || entry.name;
  });
  const text = lines.filter(Boolean).join('\n');
  if (!text) {
    ElMessage.warning('暂无可复制内容');
    return;
  }
  try {
    if (navigator.clipboard) {
      await navigator.clipboard.writeText(text);
    } else {
      const textarea = document.createElement('textarea');
      textarea.value = text;
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand('copy');
      document.body.removeChild(textarea);
    }
    ElMessage.success('复制成功');
  } catch (err) {
    console.error('Failed to copy text: ', err);
    ElMessage.error('复制失败');
  }
};
</script>

<template>
  <section v-if="running || entries.length" class="run-progress" aria-label="分析进展" :aria-busy="running">
    <div class="progress-heading">
      <div class="progress-heading-left">
        <img
          class="agent-task-img"
          src="@/assets/images/modules/agent/progress.svg"
          alt=""
        />
        <h3>分析进展</h3>
        <span>本轮执行记录</span>
      </div>
      <span v-if="running" class="live-indicator">
      <i />正在分析 · {{ stageNameMap[currentStage]||stageLabel(currentStage) }}</span>
      <span v-else class="copy-btn" @click.stop="copyContent()">一键复制</span>
    </div>
    <div ref="viewport" class="progress-viewport" @scroll="onScroll">
      <article v-for="entry in entries" :key="entry.id" :class="['progress-entry', entry.kind]">
        <MarkdownContent v-if="entry.kind === 'text'" :content="entry.text" />
        <div
          v-else-if="entry.kind === 'async_event'"
          class="async-event-entry"
          :class="{ 'is-error': entry.isError, 'is-completed': entry.isCompleted }"
        >
          <span class="async-event-title">{{ entry.title }}</span>
          <span v-if="entry.detail" class="async-event-detail">{{ entry.detail }}</span>
          <time v-if="entry.time" class="async-event-time">{{ entry.time }}</time>
        </div>
        <details v-else class="tool-details">
          <summary>
            <span class="tool-details-bg" :title="toolState(entry.state)">
              <img
                v-if="entry.name == 'bd_search'"
                src="@/assets/images/modules/agent/webSearch.svg"
                alt=""
              />
              <img
                v-if="entry.name == 'load_skill_through_path'"
                src="@/assets/images/modules/agent/loadSkill.svg"
                alt=""
              />
              <img
                v-if="entry.name == 'UpdateStage'"
                src="@/assets/images/modules/agent/update.svg"
                alt=""
              />
              {{ toolNameMap[entry.name]||entry.name }}
              <div class="arrow-icons">
                <img
                  src="@/assets/images/modules/agent/right.svg"
                  alt="展开"
                  class="arrow-icon icon-closed"
                />
                <img
                  src="@/assets/images/modules/agent/open.svg"
                  alt="收起"
                  class="arrow-icon icon-opened"
                />
              </div>
              <!-- <img
                src="@/assets/images/modules/agent/right.svg"
                alt=""
              /> -->
            </span>
            <!-- <small :class="entry.state">{{ toolState(entry.state) }}</small> -->
            <span :title="toolState(entry.state)" class="tool-icon">
              <HzIcon :color="getStateColor(entry.state)">
                <component :is="getStateIcon(entry.state)" />
              </HzIcon>
            </span>
          </summary>
          <div class="tool-detail-body">
            <div class="tool-body-entry">
              <p>调用 ID：{{ entry.callId }}</p>
              <strong>调用参数</strong><pre v-if="entry.arguments">{{ formatDetail(entry.arguments) }}</pre><p v-else>此执行记录未保存调用参数。</p>
              <strong>工具返回</strong><pre v-if="entry.output">{{ formatDetail(entry.output) }}</pre><pre v-if="entry.data.length">{{ JSON.stringify(entry.data, null, 2) }}</pre><p v-if="!entry.output && !entry.data.length">{{ running && entry.state === 'RUNNING' ? '等待工具返回…' : '此执行记录未保存工具返回内容。' }}</p>
            </div>
          </div>
        </details>
      </article>
      <div v-if="running" class="stream-wait"><span class="stream-dots"><i /><i /><i /></span>{{ entries.length ? '分析进行中，等待下一段输出…' : '正在准备分析，等待模型输出…' }}</div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.async-event-entry {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  padding: 6px 10px;
  border-radius: 6px;
  background: #f5f9ff;
  border: 1px solid #dbe8fb;
  color: #365780;
  font-size: 12px;
  line-height: 1.45;

  &.is-error {
    background: #fff2f2;
    border-color: #f6caca;
    color: #cf2a2a;
  }

  &.is-completed {
    background: #eefaf3;
    border-color: #c9ebd7;
    color: #1a8a4b;
  }
}

.async-event-title {
  font-weight: 600;
}

.async-event-detail {
  color: inherit;
  opacity: 0.9;
}

.async-event-time {
  margin-left: auto;
  font-size: 11px;
  color: #8a9bb3;
}
</style>
