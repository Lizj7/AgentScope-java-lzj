import { computed } from 'vue';
import { extractMessageTasks } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';

/**
 * 对话消息流展示判定（单一职责）：
 * - 计算最后一条用户消息、消息下可展示的子任务列表、正文 Markdown 及思考中兜底条件
 * - 解析子任务关联的智能体中文名
 */
export function useMessageDisplay({
  conversation,
  agents,
  taskMetaMap,
  simpleAgentId,
  activeToolLabel,
}) {
  const lastUserMessage = computed(() => {
    const users = (conversation.value?.messages ?? []).filter((m) => m.role === 'user');
    return users[users.length - 1] || null;
  });

  function messageSubtasks(message) {
    return extractMessageTasks(message).filter(
      (t) => t && (!simpleAgentId.value || t.agentId !== simpleAgentId.value)
    );
  }

  function displayContent(message) {
    if (!message || message.role !== 'assistant') return '';
    if (!message.taskSessionId) {
      return message.content || '';
    }
    const t = message.task;
    if (t?.status === 'succeeded' && t.outputText && !t.currentStage) {
      return t.outputText;
    }
    if (!t || (t.status === 'succeeded' && (!t.agentId || t.agentId === simpleAgentId.value))) {
      return message.content || '';
    }
    return '';
  }

  function shouldShowThinking(message) {
    if (!message || message.role !== 'assistant') return false;
    if (displayContent(message) || messageSubtasks(message).length > 0) return false;
    return (
      (message.task && message.task.status === 'running') ||
      (message.status === 'pending' && !activeToolLabel.value)
    );
  }

  function resolveAgentName(task) {
    if (!task) return '';
    return (
      taskMetaMap.value?.[task.id]?.agentName ||
      agents.value.find((a) => a.id === task.agentId)?.name ||
      ''
    );
  }

  return {
    lastUserMessage,
    messageSubtasks,
    displayContent,
    shouldShowThinking,
    resolveAgentName,
  };
}
