<script setup>
import { computed, nextTick, onMounted, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import MarkdownContent from '../components/common/MarkdownContent.vue'
import AgentTaskCard from '../components/sessions/AgentTaskCard.vue'
import { agentsApi } from '../api/modules/agents'
import { modelsApi } from '../api/modules/models'
import { conversationsApi } from '../api/modules/conversations'
import '../styles/chat.css'
const route = useRoute()
const router = useRouter()
const conversations = ref([])
const conversation = ref(null)
const agents = ref([])
const models = ref([])
const modelName = ref('')
const input = ref('')
const selectedAgent = ref(null)
const busy = ref(false)
const loading = ref(false)
const error = ref('')
const picker = ref(false)
const query = ref('')
const mentionStart = ref(-1)
const mentionEnd = ref(-1)
const editor = ref(null)
const messageList = ref(null)
const pendingSend = ref(null)
const candidates = computed(() => agents.value.filter(item => item.name.toLowerCase().includes(query.value.toLowerCase())))
const generating = computed(() => conversation.value?.status === 'running')
const canSend = computed(() => !busy.value && !loading.value && !generating.value && input.value.trim() && modelName.value)
let timer
let controller
let streamController
let generation = 0
function stopPolling() {
  generation += 1
  window.clearTimeout(timer)
  controller?.abort()
  streamController?.abort()
}
function upsert(value) {
  conversations.value = [value, ...conversations.value.filter(item => item.id !== value.id)]
}
function apply(value) {
  conversation.value = value
  window.sessionStorage.setItem('agentscope:lastConversation', value.id)
  upsert(value)
}
async function scrollToEnd() {
  await nextTick()
  messageList.value?.scrollTo?.({ top: messageList.value.scrollHeight, behavior: 'smooth' })
}
function needsPolling(value) {
  return value?.status === 'running' || value?.messages?.some(item => ['running', 'waiting_human'].includes(item.task?.status))
}
function schedule() {
  window.clearTimeout(timer)
  if (conversation.value && needsPolling(conversation.value)) {
    const current = generation
    timer = window.setTimeout(() => void refresh(current), 1500)
  }
}
async function refresh(current = generation) {
  const id = conversation.value?.id
  if (!id) return
  controller?.abort()
  const requestController = new AbortController()
  controller = requestController
  try {
    const value = await conversationsApi.get(id, requestController.signal)
    if (current !== generation || conversation.value?.id !== id) return
    apply(value)
    schedule()
  }
  catch (reason) {
    if (requestController.signal.aborted || current !== generation) return
    error.value = reason.message
    timer = window.setTimeout(() => void refresh(current), 3000)
  }
}
async function open(id) {
  stopPolling()
  const current = generation
  loading.value = true
  busy.value = false
  error.value = ''
  input.value = ''
  selectedAgent.value = null
  pendingSend.value = null
  conversation.value = null
  try {
    const value = await conversationsApi.get(id)
    if (current !== generation) return
    apply(value)
    if (models.value.includes(value.model_name)) modelName.value = value.model_name
    await router.replace({ path: '/runs', query: { conversation: id } })
    schedule()
    void scrollToEnd()
  }
  catch (reason) { if (current === generation) error.value = reason.message }
  finally { if (current === generation) loading.value = false }
}
async function newConversation() {
  stopPolling()
  busy.value = false
  conversation.value = null
  input.value = ''
  selectedAgent.value = null
  picker.value = false
  pendingSend.value = null
  error.value = ''
  await router.replace({ path: '/runs' })
}
function onInput(event) {
  const caret = event.target.selectionStart
  const prefix = input.value.slice(0, caret)
  const match = prefix.match(/(?:^|\s)@([^@\s]*)$/)
  picker.value = Boolean(match) && !selectedAgent.value
  query.value = match?.[1] ?? ''
  mentionStart.value = match ? prefix.lastIndexOf('@') : -1
  mentionEnd.value = caret
}
function showPicker() {
  picker.value = !picker.value
  query.value = ''
  mentionStart.value = -1
}
function chooseAgent(agent) {
  selectedAgent.value = agent
  if (mentionStart.value >= 0) {
    input.value = input.value.slice(0, mentionStart.value) + input.value.slice(mentionEnd.value)
  }
  picker.value = false
  mentionStart.value = -1
  editor.value?.focus()
}
function retryTarget(message) {
  return conversation.value?.messages.find(item => item.request_id === message.request_id && item.role === 'user') || message
}
function onKeydown(event) {
  if (event.key === 'Escape') picker.value = false
  if (event.key === 'Enter' && !event.isComposing && (event.ctrlKey || event.metaKey) && canSend.value) {
    event.preventDefault()
    void send()
  }
}
async function send(retryMessage) {
  if (busy.value || loading.value || generating.value) return
  if (!retryMessage && !canSend.value) return
  busy.value = true
  error.value = ''
  stopPolling()
  const current = generation
  try {
    if (!conversation.value) {
      const created = await conversationsApi.create(modelName.value)
      if (current !== generation) return
      apply(created)
      await router.replace({ path: '/runs', query: { conversation: created.id } })
    }
    const body = retryMessage ? {
      request_id: retryMessage.request_id, content: retryMessage.content,
      agent_id: retryMessage.agent_id, model_name: retryMessage.model_name,
    } : { content: input.value, agent_id: selectedAgent.value?.id ?? null, model_name: modelName.value }
    if (!retryMessage) {
      const previous = pendingSend.value
      body.request_id = previous && previous.content === body.content && previous.agent_id === body.agent_id && previous.model_name === body.model_name
        ? previous.request_id : crypto.randomUUID()
      pendingSend.value = { ...body }
    }
    const id = conversation.value.id
    streamController = new AbortController()
    const value = await conversationsApi.send(id, body, event => {
      if (current !== generation || conversation.value?.id !== id) return
      if (event.type === 'accepted') {
        apply(event.data)
        if (!retryMessage) {
          input.value = ''
          selectedAgent.value = null
          picker.value = false
        }
      }
      if (event.type === 'delta' && event.data.request_id === body.request_id) {
        const messages = conversation.value.messages
        let reply = messages.find(message => message.role === 'assistant' && message.request_id === body.request_id)
        if (!reply) {
          reply = { id: `stream-${body.request_id}`, role: 'assistant', content: '', request_id: body.request_id,
            agent_id: null, model_name: body.model_name, status: 'pending' }
          messages.push(reply)
          reply = messages.at(-1)
        }
        reply.content += event.data.text
        void scrollToEnd()
      }
    }, streamController.signal)
    if (current !== generation || conversation.value?.id !== id) return
    apply(value)
    if (!retryMessage) {
      input.value = ''
      selectedAgent.value = null
      picker.value = false
      pendingSend.value = null
    }
    schedule()
    void scrollToEnd()
  }
  catch (reason) {
    if (current === generation) {
      error.value = reason.message
      await refresh(current)
    }
  }
  finally { if (current === generation) busy.value = false }
}
watch(() => conversation.value?.messages?.length, () => void scrollToEnd())
watch(() => route.query.conversation, (id) => {
  if (typeof id === 'string' && id !== conversation.value?.id) void open(id)
  else if (!id && conversation.value) void newConversation()
})
onMounted(async () => {
  loading.value = true
  const current = generation
  const loaded = await Promise.allSettled([conversationsApi.list(), modelsApi.list(), agentsApi.list()])
  if (current !== generation) return
  if (loaded[0].status === 'fulfilled') conversations.value = loaded[0].value
  else error.value = loaded[0].reason.message
  if (loaded[1].status === 'fulfilled') {
    models.value = loaded[1].value.models
    modelName.value = loaded[1].value.default_model
  }
  else error.value = loaded[1].reason.message
  if (loaded[2].status === 'fulfilled') agents.value = loaded[2].value
  loading.value = false
  if (typeof route.query.conversation === 'string') await open(route.query.conversation)
})
onScopeDispose(() => { stopPolling() })
</script>

<template>
  <AppShell class="chat-shell" title="对话" eyebrow="CONVERSATIONS">
    <div class="chat-layout">
      <aside class="panel chat-history" aria-label="聊天历史">
        <button type="button" :disabled="busy || loading" @click="newConversation">＋ 新建对话</button>
        <p v-if="!conversations.length" class="form-hint">暂无历史对话</p>
        <button v-for="item in conversations" :key="item.id" class="chat-history-item" :class="{ active: conversation?.id === item.id }" type="button" :disabled="busy" @click="open(item.id)">{{ item.title }}</button>
      <RouterLink class="chat-legacy-link" :to="{ path: '/tasks', query: { view: 'history', ...(conversation ? { conversation: conversation.id } : {}) } }">查看分析任务历史</RouterLink>
      </aside>
      <section class="panel chat-main">
        <div class="chat-heading"><strong>{{ conversation?.title || '新对话' }}</strong><small>当前会话记忆 · 普通对话 / @ 智能体</small></div>
        <div ref="messageList" class="chat-messages" aria-live="polite" aria-label="对话消息">
          <div v-if="!conversation?.messages?.length" class="chat-empty"><h2>有什么可以帮你？</h2><p>直接发送消息开始多轮对话。输入 @ 并选择智能体，可以发起专业分析。</p></div>
          <article v-for="message in conversation?.messages ?? []" :key="message.id" class="chat-message" :class="message.role">
            <small>{{ message.role === 'user' ? '你' : message.task_session_id ? '智能体' : '助手' }}<span v-if="message.role === 'user' && message.agent_id"> · @{{ agents.find(item => item.id === message.agent_id)?.name || '智能体' }}</span></small>
            <p v-if="message.role === 'user'" class="chat-user-text">{{ message.content }}</p>
            <MarkdownContent v-else :content="message.content" />
            <AgentTaskCard v-if="message.task" :task="message.task" @refresh="refresh()" />
            <p v-if="message.status === 'pending'" class="form-hint">{{ message.role === 'user' ? '已发送，正在等待回复…' : '正在回复…' }}</p>
            <div v-if="message.status === 'failed'" class="chat-failure"><p role="alert">{{ message.error_message }}</p><button v-if="message.id === conversation.messages.at(-1)?.id" type="button" :disabled="busy || generating" @click="send(retryTarget(message))">重试此消息</button></div>
          </article>
          <p v-if="busy && !conversation?.messages?.some(message => message.status === 'pending')" class="form-hint" role="status">正在发送…</p>
        </div>
        <form class="form chat-composer" aria-label="发送消息" @submit.prevent="send()">
          <div v-if="selectedAgent" class="chat-mention">@{{ selectedAgent.name }}<button type="button" :disabled="busy" aria-label="取消本轮智能体" @click="selectedAgent = null">×</button></div>
          <div v-if="picker" class="chat-agent-picker" aria-label="选择智能体">
            <button v-for="agent in candidates" :key="agent.id" type="button" @click="chooseAgent(agent)">@{{ agent.name }}<small>{{ agent.description }}</small></button>
            <p v-if="!candidates.length">没有匹配的智能体，仍可进行普通对话。</p>
          </div>
          <textarea ref="editor" v-model="input" :disabled="busy || loading || generating" maxlength="12000" rows="3" placeholder="发送消息，输入 @ 选择智能体…" aria-label="消息内容" @input="onInput" @keydown="onKeydown" />
          <div class="chat-toolbar"><div><button type="button" class="secondary" :disabled="busy || loading || generating || !agents.length" @click="showPicker">@ 智能体</button><label><span class="sr-only">聊天模型</span><select v-model="modelName" :disabled="busy || generating" aria-label="聊天模型"><option v-for="name in models" :key="name" :value="name">{{ name }}</option></select></label></div><button :disabled="!canSend">{{ busy || generating ? '生成中…' : selectedAgent ? '发送并分析' : '发送' }} ↑</button></div>
          <small class="form-hint">Ctrl / ⌘ + Enter 发送 · @ 仅对当前消息生效</small>
          <ErrorNotice :message="error" />
        </form>
      </section>
    </div>
  </AppShell>
</template>
