import { computed } from 'vue'

/**
 * 提取单条消息关联的全部子任务（兼容 tasks[] 与历史单任务 task）。
 */
export function extractMessageTasks(message) {
  if (!message) {
    return []
  }
  if (Array.isArray(message.tasks) && message.tasks.length > 0) {
    return message.tasks
  }
  return message.task ? [message.task] : []
}

/**
 * 对话消息流展示辅助（单一职责）：
 * - 计算空对话态、单条消息子任务列表、正文 Markdown 及失败重试目标
 */
export function useMessageDisplay({ conversation }) {
  const emptyConversation = computed(() => !conversation.value?.messages?.length)

  function messageTasks(message) {
    return extractMessageTasks(message)
  }

  function displayContent(message) {
    if (message.role !== 'assistant') {
      return null
    }
    if (!message.taskSessionId) {
      return message.content || null
    }
    const { task: t } = message
    if (t?.status === 'succeeded' && t.outputText && !t.currentStage) {
      return t.outputText
    }
    if (!t || (t?.status === 'succeeded' && !t.agentId)) {
      return message.content
    }
    return null
  }

  function retryTarget(message) {
    return (
      conversation.value?.messages?.find(
        (item) => item.requestId === message.requestId && item.role === 'user'
      ) || message
    )
  }

  return {
    emptyConversation,
    messageTasks,
    displayContent,
    retryTarget
  }
}
