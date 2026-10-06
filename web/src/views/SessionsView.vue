<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import HumanMessage from '../components/sessions/HumanMessage.vue'
import HumanReviewPanel from '../components/sessions/HumanReviewPanel.vue'
import StageResultsPanel from '../components/sessions/StageResultsPanel.vue'
import RunProgressPanel from '../components/sessions/RunProgressPanel.vue'
import StatusBadge from '../components/common/StatusBadge.vue'
import MarkdownContent from '../components/common/MarkdownContent.vue'
import { modelsApi } from '../api/modules/models'
import { agentsApi } from '../api/modules/agents'
import { ApiError } from '../api/client'
import { sessionsApi } from '../api/modules/sessions'
import { useSessionPolling } from '../composables/useSessionPolling'
import { useSessionStore } from '../stores/session'
import { formatTime, isLegacyMcpSnapshotError, latestStageResults, stageLabel, workflowErrorText } from '../utils/display'
const route = useRoute()
const returnToChat = computed(() => {
  const id = route?.query?.conversation || window.sessionStorage.getItem('agentscope:lastConversation')
  return { path: '/runs', query: typeof id === 'string' && id ? { conversation: id } : {} }
})
const store = useSessionStore()
// Each visit starts in history; selecting a task opens its details.
store.selectedId = null
const agents = ref([])
const agentId = ref('')
const inputText = ref('')
const models = ref([])
const modelName = ref('')
const defaultModel = ref('')
watch(agentId, (id) => {
  const preferred = agents.value.find(agent => agent.id === id)?.model_name
  modelName.value = models.value.includes(preferred) ? preferred : defaultModel.value
})
const busy = ref(false)
const activeView = ref('history')
watch(() => route?.query?.view, (view) => {
  if (view === 'history') activeView.value = 'history'
})
function openSession(id) {
  store.selectedId = id
  activeView.value = 'detail'
}
const error = ref('')
const reviewError = ref(null)
const selected = computed(() => store.selected)
const sessionIncompatible = computed(() => isLegacyMcpSnapshotError(selected.value?.last_run_error))
// Stage report is authoritative; a distinct completion reply remains available separately.
const report = computed(() => latestStageResults(selected.value?.stage_results ?? []).find(item => item.stage_code === 'report_generation'))
const finalReport = computed(() => report.value?.content_markdown || selected.value?.output_text || '')
const otherStages = computed(() => (selected.value?.stage_results ?? []).filter(item => item.stage_code !== 'report_generation' || !report.value?.content_markdown))
const visibleMessages = computed(() => (selected.value?.messages ?? []).filter(message => {
  const text = message.content.trim()
  return text !== "I'm waiting for your permission or the external execution to finish."
    && !(message.role === 'assistant' && [finalReport.value.trim(), selected.value?.output_text?.trim()].includes(text))
}))
const completionReply = computed(() => selected.value?.output_text && selected.value.output_text.trim() !== finalReport.value.trim() ? selected.value.output_text : '')

const { pollingError } = useSessionPolling(selected, store.upsert)
async function load() {
  const [nextAgents, sessions, catalog] = await Promise.all([agentsApi.list(), sessionsApi.list(), modelsApi.list()])
  models.value = catalog.models
  defaultModel.value = catalog.default_model
  if (!models.value.includes(modelName.value))
    modelName.value = catalog.default_model
  agents.value = nextAgents
  store.replace(sessions)
  if (!agentId.value)
    agentId.value = nextAgents[0]?.id ?? ''
}
function onComposerKeydown(event) {
  // Keep Enter available for multiline news; Ctrl/Cmd+Enter submits through native validation.
  if (event.key === 'Enter' && (event.ctrlKey || event.metaKey) && !event.isComposing && !busy.value) {
    event.preventDefault()
    event.currentTarget.form.requestSubmit()
  }
}
async function create() {
  busy.value = true
  error.value = ''
  try {
    const value = await sessionsApi.create({ agent_id: agentId.value, input_text: inputText.value, model_name: modelName.value })
    store.upsert(value)
    openSession(value.id)
    inputText.value = ''
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
async function retry() {
  if (!selected.value)
    return
  busy.value = true
  error.value = ''
  try {
    store.upsert(await sessionsApi.retry(selected.value.id))
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
watch(() => selected.value?.pending_interaction?.id, () => { reviewError.value = null; })
async function respond(response) {
  const interaction = selected.value?.pending_interaction
  if (busy.value || !selected.value || !interaction)
    return
  busy.value = true
  error.value = ''
  reviewError.value = null
  try {
    store.upsert(await sessionsApi.respond(selected.value.id, interaction.id, response))
  }
  catch (reason) {
    if (reason instanceof ApiError && reason.status === 422) {
      reviewError.value = { interactionId: interaction.id, message: `审核提交未通过校验：${reason.message}。请修改后重新提交，已填写内容已保留。` }
    }
    else
      error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
onMounted(() => void load().catch((reason) => { error.value = reason.message; }))
</script>

<template>
  <AppShell class="sessions-shell" title="智能体任务" eyebrow="AGENT SESSIONS">
    <nav class="mode-switch task-views" aria-label="任务视图">
      <RouterLink class="return-to-chat" :to="returnToChat">← 返回对话</RouterLink>
      <button type="button" :class="{ active: activeView === 'detail' }" :aria-pressed="activeView === 'detail'" @click="activeView = 'detail'">任务详情</button>
      <button type="button" :class="{ active: activeView === 'history' }" :aria-pressed="activeView === 'history'" @click="activeView = 'history'">历史记录 · {{ store.items.length }}</button>
    </nav>
    <ErrorNotice :message="error" />
    <div v-show="activeView === 'detail'" class="run-layout">

      <section class="panel result-panel">
        <div v-if="!selected" class="task-empty empty">从历史记录中选择任务，查看分析进度和结果；也可在下方创建新任务。</div>
        <template v-else>
          <div class="result-heading"><div><small>SESSION</small><h3>{{ selected.title }}</h3></div><StatusBadge :status="selected.status" /></div>
          <p v-if="selected.model_name" class="form-hint">分析模型：{{ selected.model_name }}</p>
          <div class="session-stage"><small>当前阶段</small><strong>{{ stageLabel(selected.current_stage) }}</strong><span>{{ formatTime(selected.updated_at) }}</span></div>
          <ErrorNotice :message="pollingError" />
          <details class="task-input-details"><summary>查看任务输入</summary><div class="input-quote"><p>{{ selected.input_text }}</p></div></details>
          <div v-if="selected.last_run_error" class="run-error">{{ workflowErrorText(selected.last_run_error) }}</div>
          <button v-if="selected.status === 'failed'" type="button" class="retry-button" :disabled="busy" @click="retry">从当前阶段继续</button>
          <HumanReviewPanel v-if="selected.pending_interaction && !sessionIncompatible" :key="selected.pending_interaction.id" :interaction="selected.pending_interaction" :busy="busy" :validation-error="reviewError?.interactionId === selected.pending_interaction.id ? reviewError.message : undefined" @submit="respond" />
          <RunProgressPanel :key="selected.id" :events="selected.events ?? []" :running="selected.status === 'running'" :current-stage="selected.current_stage" :final-texts="[selected.output_text, finalReport]" />
          <StageResultsPanel :items="otherStages" :current-stage="selected.current_stage" :running="selected.status === 'running'" />
          <details v-if="visibleMessages.length" class="message-list"><summary>查看会话消息</summary><HumanMessage v-for="message in visibleMessages" :key="message.id" :role="message.role" :content="message.content" :metadata="message.metadata_json ?? {}" /></details>
          <section v-if="finalReport" class="final-output"><h3>最终报告</h3><MarkdownContent :content="finalReport" /><details v-if="report" class="report-data"><summary>查看报告结构化数据</summary><pre>{{ JSON.stringify(report.data_json, null, 2) }}</pre></details><details v-if="completionReply" class="completion-reply"><summary>查看任务完成回复</summary><MarkdownContent :content="completionReply" /></details></section>
        </template>
      </section>
      <form class="panel form task-composer" aria-label="发起任务" @submit.prevent="create">
        <label class="composer-input"><span class="sr-only">任务输入</span><textarea v-model="inputText" rows="2" required maxlength="100000" placeholder="输入新闻或描述需要分析的任务…" @keydown="onComposerKeydown" /></label>
        <div class="composer-toolbar">
          <div class="composer-options">
            <label><span>智能体</span><select v-model="agentId" required><option disabled value="">请选择智能体</option><option v-for="agent in agents" :key="agent.id" :value="agent.id">{{ agent.name }}</option></select></label>
            <label><span>模型</span><select v-model="modelName" required aria-label="分析模型"><option disabled value="">请选择模型</option><option v-for="model in models" :key="model" :value="model">{{ model }}</option></select></label>
          </div>
          <div class="composer-submit"><small>Ctrl / ⌘ + Enter</small><button :disabled="busy || !agents.length || !models.length || !modelName || !inputText.trim()">{{ busy ? '提交中…' : '创建任务' }} <span aria-hidden="true">↑</span></button></div>
        </div>
      </form>
    </div>
    <section v-if="activeView === 'history'" class="panel history-panel"><div class="panel-title"><h3>任务历史</h3><span>{{ store.items.length }} 项</span></div><div v-if="!store.items.length" class="empty">暂无任务记录。</div><div class="history-list"><button v-for="item in store.items" :key="item.id" type="button" class="history-row" :class="{ selected: store.selectedId === item.id }" @click="openSession(item.id)"><div><strong>{{ item.title }}</strong><p>{{ item.input_text }}</p></div><div class="history-side"><StatusBadge :status="item.status" /><span>{{ stageLabel(item.current_stage) }}</span><time>{{ formatTime(item.created_at) }}</time></div></button></div></section>
  </AppShell>
</template>
