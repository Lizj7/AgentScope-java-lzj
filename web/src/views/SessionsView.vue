<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import HumanMessage from '../components/sessions/HumanMessage.vue'
import HumanReviewPanel from '../components/sessions/HumanReviewPanel.vue'
import StageResultsPanel from '../components/sessions/StageResultsPanel.vue'
import RunProgressPanel from '../components/sessions/RunProgressPanel.vue'
import StatusBadge from '../components/common/StatusBadge.vue'
import MarkdownContent from '../components/common/MarkdownContent.vue'
import { agentsApi } from '../api/modules/agents'
import { ApiError } from '../api/client'
import { sessionsApi } from '../api/modules/sessions'
import { useSessionPolling } from '../composables/useSessionPolling'
import { useSessionStore } from '../stores/session'
import { formatTime, isLegacyMcpSnapshotError, stageLabel, workflowErrorText } from '../utils/display'
const store = useSessionStore()
const agents = ref([])
const agentId = ref('')
const inputText = ref('')
const busy = ref(false)
const activeView = ref('current')
function openSession(id) {
  store.selectedId = id
  activeView.value = 'current'
}
const error = ref('')
const reviewError = ref(null)
const selected = computed(() => store.selected)
const sessionIncompatible = computed(() => isLegacyMcpSnapshotError(selected.value?.last_run_error))
const visibleMessages = computed(() => selected.value?.messages.filter((message) => message.content.trim() !== "I'm waiting for your permission or the external execution to finish.") ?? [])
const { pollingError } = useSessionPolling(selected, store.upsert)
async function load() {
  const [nextAgents, sessions] = await Promise.all([agentsApi.list(), sessionsApi.list()])
  agents.value = nextAgents
  store.replace(sessions)
  if (!agentId.value)
    agentId.value = nextAgents[0]?.id ?? ''
  if (!store.selectedId && sessions.length)
    store.selectedId = sessions[0].id
}
async function create() {
  busy.value = true
  error.value = ''
  try {
    const value = await sessionsApi.create({ agent_id: agentId.value, input_text: inputText.value })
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
  <AppShell title="智能体任务" eyebrow="AGENT SESSIONS">
    <nav class="mode-switch task-views" aria-label="任务视图">
      <button type="button" :class="{ active: activeView === 'current' }" :aria-pressed="activeView === 'current'" @click="activeView = 'current'">当前任务</button>
      <button type="button" :class="{ active: activeView === 'history' }" :aria-pressed="activeView === 'history'" @click="activeView = 'history'">历史记录 · {{ store.items.length }}</button>
    </nav>
    <div v-show="activeView === 'current'" class="run-layout">
      <form class="panel form run-form" @submit.prevent="create"><h3>发起任务</h3><label>智能体<select v-model="agentId" required><option disabled value="">请选择智能体</option><option v-for="agent in agents" :key="agent.id" :value="agent.id">{{ agent.name }}</option></select></label><label>任务输入<textarea v-model="inputText" rows="10" required maxlength="100000" placeholder="描述需要智能体完成的任务" /></label><small class="form-hint">任务会固定当前 SKILL 与 MCP 配置快照，并按主控工作流执行。</small><ErrorNotice :message="error" /><button :disabled="busy || !agents.length">{{ busy ? '提交中…' : '创建任务' }}</button></form>
      <section class="panel result-panel">
        <div v-if="!selected" class="empty">创建任务或从历史记录中选择一个会话。</div>
        <template v-else>
          <div class="result-heading"><div><small>SESSION</small><h3>{{ selected.title }}</h3></div><StatusBadge :status="selected.status" /></div>
          <div class="session-stage"><small>当前阶段</small><strong>{{ stageLabel(selected.current_stage) }}</strong><span>{{ formatTime(selected.updated_at) }}</span></div>
          <ErrorNotice :message="pollingError" />
          <div class="input-quote"><small>任务输入</small><p>{{ selected.input_text }}</p></div>
          <div v-if="selected.last_run_error" class="run-error">{{ workflowErrorText(selected.last_run_error) }}</div>
          <button v-if="selected.status === 'failed'" type="button" class="retry-button" :disabled="busy" @click="retry">从当前阶段继续</button>
          <HumanReviewPanel v-if="selected.pending_interaction && !sessionIncompatible" :key="selected.pending_interaction.id" :interaction="selected.pending_interaction" :busy="busy" :validation-error="reviewError?.interactionId === selected.pending_interaction.id ? reviewError.message : undefined" @submit="respond" />
          <RunProgressPanel :key="selected.id" :events="selected.events ?? []" :running="selected.status === 'running'" :current-stage="selected.current_stage" />
          <StageResultsPanel :items="selected.stage_results" :current-stage="selected.current_stage" :running="selected.status === 'running'" />
          <section v-if="visibleMessages.length" class="message-list"><h3>会话消息</h3><HumanMessage v-for="message in visibleMessages" :key="message.id" :role="message.role" :content="message.content" :metadata="message.metadata_json" /></section>
          <section v-if="selected.output_text" class="final-output"><h3>最终结果</h3><MarkdownContent :content="selected.output_text" /></section>
        </template>
      </section>
    </div>
    <section v-if="activeView === 'history'" class="panel history-panel"><div class="panel-title"><h3>任务历史</h3><span>{{ store.items.length }} 项</span></div><div v-if="!store.items.length" class="empty">暂无任务记录。</div><div class="history-list"><button v-for="item in store.items" :key="item.id" type="button" class="history-row" :class="{ selected: store.selectedId === item.id }" @click="openSession(item.id)"><div><strong>{{ item.title }}</strong><p>{{ item.input_text }}</p></div><div class="history-side"><StatusBadge :status="item.status" /><span>{{ stageLabel(item.current_stage) }}</span><time>{{ formatTime(item.created_at) }}</time></div></button></div></section>
  </AppShell>
</template>
