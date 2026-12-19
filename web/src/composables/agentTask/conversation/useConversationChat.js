import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { v4 as uuidv4 } from 'uuid'
import {
  agentCreate,
  agentSend,
  agentConversationById,
  agentStop
} from '@/apis/agent'

/**
 * PC 端会话生命周期、SSE 流式发送与停止控制（单一职责）：
 * - 管理会话打开/新建、路由与侧边栏 Store 联动
 * - 管理主智能体流式 SSE 发送（accepted/tool_status/task_dispatched/delta）与停止生成
 */
export function useConversationChat({
  agentStore,
  conversation,
  messageList,
  input,
  models,
  modelName,
  selectedAgent,
  attachedImages,
  fileImagePath,
  error,
  busy,
  loading,
  getGeneration,
  stopPolling,
  schedule,
  refresh,
  refreshTaskBoard,
  resetTaskBoard,
  resetMentionState,
  clearAttachedImages,
  registerStreamAbort
}) {
  const route = useRoute()
  const router = useRouter()
  const { isNewChat, chatHistoryId, conversations } = storeToRefs(agentStore)

  const pendingSend = ref(null)
  const activeToolLabel = ref('')
  let streamController = null

  if (registerStreamAbort) {
    registerStreamAbort(() => {
      streamController?.abort()
    })
  }

  const conversationId = computed(() => conversation.value?.id)
  const generating = computed(() => conversation.value?.status === 'running')
  const canSend = computed(() => !loading.value && Boolean(modelName.value))

  async function scrollToEnd() {
    await nextTick()
    messageList.value?.scrollTo?.({
      top: messageList.value.scrollHeight,
      behavior: 'smooth'
    })
  }

  function upsert(value) {
    if (!value?.id || value.archived || agentStore.historyTab === 'archived') {
      return
    }
    const merged = [
      value,
      ...conversations.value.filter((item) => item.id !== value.id)
    ]
    merged.sort((a, b) => {
      const ta =
        new Date((a.updatedAtStr || a.updatedAt || '').replace(' ', 'T')).getTime() || 0
      const tb =
        new Date((b.updatedAtStr || b.updatedAt || '').replace(' ', 'T')).getTime() || 0
      return tb - ta
    })
    conversations.value = merged
  }

  function apply(value, type) {
    conversation.value = value
    window.sessionStorage.setItem('agentscope:lastConversation', value.id)
    if (type === 'open') {
      agentStore.setMainLoad(false)
      return
    }
    upsert(value)
  }

  async function open(id) {
    stopPolling()
    const current = getGeneration()
    loading.value = true
    busy.value = false
    error.value = ''
    input.value = ''
    clearAttachedImages()
    resetMentionState()
    pendingSend.value = null
    conversation.value = null
    resetTaskBoard()
    activeToolLabel.value = ''
    try {
      const value = await agentConversationById({ id })
      if (current !== getGeneration()) {
        return
      }
      apply(value, 'open')
      refreshTaskBoard(id)
      if (models.value.includes(value.modelName)) {
        modelName.value = value.modelName
      }
      await router.replace({ path: '/agentTask', query: { conversation: id } })
      schedule()
      scrollToEnd()
    } catch (reason) {
      if (current === getGeneration()) {
        error.value = reason?.message || '加载对话失败'
      }
    } finally {
      if (current === getGeneration()) {
        loading.value = false
      }
    }
  }

  async function newConversation() {
    stopPolling()
    busy.value = false
    conversation.value = null
    resetTaskBoard()
    activeToolLabel.value = ''
    input.value = ''
    clearAttachedImages()
    resetMentionState()
    pendingSend.value = null
    error.value = ''
    isNewChat.value = false
    agentStore.setChatHistoryId('')
    await router.replace({ path: '/agentTask' })
  }

  async function stopChat() {
    const id = conversation.value?.id
    if (!id) {
      return
    }
    try {
      await agentStop(id)
    } catch (err) {
      error.value = err?.message || '停止对话失败'
    }
  }

  async function send(retryMessage) {
    if (loading.value) {
      return
    }
    // Claw 模式：后台子任务轮询期间允许继续与主智能体对话；仅主智能体自身流式回复时触发停止
    if (busy.value || generating.value) {
      await stopChat()
      return
    }
    if (!retryMessage && !canSend.value) {
      return
    }
    if (!retryMessage && !input.value.trim() && attachedImages.value.length === 0) {
      return
    }
    busy.value = true
    activeToolLabel.value = ''
    error.value = ''
    stopPolling()
    const current = getGeneration()
    try {
      if (!conversation.value) {
        const created = await agentCreate({ modelName: modelName.value })
        if (current !== getGeneration()) {
          return
        }
        apply(created)
        await router.replace({ path: '/agentTask', query: { conversation: created.id } })
      }
      const body = retryMessage
        ? {
            requestId: retryMessage.requestId,
            content: retryMessage.content,
            agentId: retryMessage.agentId,
            modelName: retryMessage.modelName
          }
        : {
            content: attachedImages.value.length > 0 ? '新会话' : input.value,
            agentId: selectedAgent.value?.id ?? null,
            modelName: modelName.value,
            webSearchEnabled: false,
            ...(attachedImages.value.length > 0 && { filePath: fileImagePath.value })
          }
      if (!retryMessage) {
        const previous = pendingSend.value
        body.requestId =
          previous &&
          previous.content === body.content &&
          previous.agentId === body.agentId &&
          previous.modelName === body.modelName
            ? previous.requestId
            : uuidv4()
        pendingSend.value = { ...body }
      }
      const id = conversation.value.id
      streamController = new AbortController()
      const value = await agentSend(
        id,
        body,
        (event) => {
          if (current !== getGeneration() || conversation.value?.id !== id) {
            return
          }
          if (event.type === 'accepted') {
            apply(event.data)
            if (!retryMessage) {
              input.value = ''
              clearAttachedImages()
              resetMentionState()
            }
          }
          if (event.type === 'tool_status' && event.data?.request_id === body.requestId) {
            activeToolLabel.value =
              event.data.status === 'running'
                ? event.data.label || '正在调用工具'
                : ''
          }
          if (
            event.type === 'task_dispatched' &&
            event.data?.request_id === body.requestId
          ) {
            const d = event.data
            const messages = conversation.value?.messages ?? []
            const reply = messages.find(
              (message) =>
                message.role === 'assistant' && message.requestId === body.requestId
            )
            if (reply) {
              if (!Array.isArray(reply.tasks)) {
                reply.tasks = []
              }
              if (!reply.tasks.some((t) => t.id === d.task_id)) {
                reply.tasks.push({
                  id: d.task_id,
                  agentId: d.agent_id,
                  title: d.title || '子智能体任务',
                  status: d.status || 'running',
                  currentStage: null,
                  stageResults: [],
                  events: []
                })
              }
            }
            refreshTaskBoard(id)
            scrollToEnd()
          }
          if (event.type === 'delta' && event.data.request_id === body.requestId) {
            const messages = conversation.value.messages
            let reply = messages.find(
              (message) =>
                message.role === 'assistant' && message.requestId === body.requestId
            )
            if (!reply) {
              reply = {
                id: `stream-${body.requestId}`,
                role: 'assistant',
                content: '',
                requestId: body.requestId,
                agentId: null,
                taskSessionId: null,
                tasks: [],
                modelName: body.modelName,
                status: 'pending'
              }
              messages.push(reply)
              reply = messages.length > 0 ? messages[messages.length - 1] : undefined
            }
            if (reply) {
              reply.content += event.data.text
            }
            scrollToEnd()
          }
        },
        streamController.signal
      )
      if (current !== getGeneration() || conversation.value?.id !== id) {
        return
      }
      activeToolLabel.value = ''
      apply(value)
      refreshTaskBoard(id)
      if (!retryMessage) {
        input.value = ''
        clearAttachedImages()
        resetMentionState()
        pendingSend.value = null
      }
      schedule()
      scrollToEnd()
    } catch (reason) {
      if (current === getGeneration()) {
        error.value = reason?.message || '发送消息失败'
        await refresh(current)
      }
    } finally {
      if (current === getGeneration()) {
        busy.value = false
        activeToolLabel.value = ''
      }
    }
  }

  watch(
    () => route.query.conversation,
    async (id) => {
      if (route.path !== '/agentTask') {
        return
      }
      try {
        if (typeof id === 'string' && id !== conversation.value?.id) {
          await open(id)
        } else if (!id && conversation.value) {
          await newConversation()
        }
      } catch (err) {
        error.value = err?.message || '切换会话失败'
      }
    },
    { immediate: true }
  )

  watch(conversations, (list) => {
    if (!conversation.value?.id || !Array.isArray(list)) {
      return
    }
    const matched = list.find((item) => item.id === conversation.value.id)
    if (matched && matched.title && matched.title !== conversation.value.title) {
      conversation.value = { ...conversation.value, title: matched.title }
    }
  })

  watch(
    chatHistoryId,
    (newId) => {
      if (newId) {
        open(newId)
      }
    },
    { immediate: false }
  )

  watch(
    isNewChat,
    () => {
      newConversation()
    },
    { immediate: false }
  )

  return {
    conversationId,
    activeToolLabel,
    generating,
    canSend,
    apply,
    open,
    newConversation,
    send,
    stopChat,
    scrollToEnd
  }
}
