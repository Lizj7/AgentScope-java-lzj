import { useRoute } from 'vue-router';
import { ref, computed, nextTick } from 'vue';
import { storeToRefs } from 'pinia';
import { alertMessage, modalConfirm } from '@/common/utils/toolJS/messageToast';
import { agentConversationById, agentStop } from '@/pages/FS_riskagent/apis/agent';
import { useTaskBoard } from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskBoard';
import { useConversationPolling } from '@/pages/FS_riskagent/composables/riskTaskPage/useConversationPolling';
import { useSseStream } from '@/pages/FS_riskagent/composables/riskTaskPage/useSseStream';
import { useSubtaskActions } from '@/pages/FS_riskagent/composables/riskTaskPage/useSubtaskActions';
import { v4 as uuidv4 } from 'uuid';

const EMPTY_AGENT = { modelName: '请选择智能体', modelCode: '' };

/**
 * 对话主流程编排（单一职责）：
 * - 负责主智能体消息发送、流式增量合并、停止生成与滚动定位
 * - 将看板/产物、后台轮询、SSE 传输、单子任务操作分别委托给独立 composable
 */
export function useConversation(options) {
  const {
    currenBigModel,
    currentAgent,
    isWebActive,
    chatInputBarRef,
    executionScrollRef,
    agentStore,
    loading,
    input,
  } = options;

  const route = useRoute();
  const { conversations } = storeToRefs(agentStore);

  const conversation = ref({});
  const activeToolLabel = ref('');
  const loadingChat = ref(false);
  const placeholder = ref('');
  const busy = ref(false);
  const isSupervisorReplying = ref(false);
  const messageList = ref(null);
  const pendingSend = ref(null);
  const picker = ref(false);
  const error = ref('');

  // 仅主智能体自身正在生成回复时为 true
  const generating = computed(() => conversation.value?.status === 'running');
  // 后台子任务运行/排队不锁定输入栏
  const isSending = computed(
    () => busy.value || generating.value || isSupervisorReplying.value
  );

  function upsert(value) {
    if (!value?.id) return;
    conversations.value = [
      value,
      ...conversations.value.filter((item) => item.id !== value.id),
    ];
  }

  function apply(value) {
    if (!value) return;
    conversation.value = value;
    if (value.id) {
      window.sessionStorage.setItem('agentscope:lastConversation', value.id);
      upsert(value);
    }
  }

  async function scrollToEnd() {
    await nextTick();
    const target = executionScrollRef.value || messageList.value;
    target?.scrollTo?.({
      top: target.scrollHeight,
      behavior: 'smooth',
    });
  }

  // 1. 子任务看板与工作区产物
  const {
    taskBoard,
    workspaceFiles,
    tasks,
    taskMetaMap,
    boardCounts,
    refreshTaskBoard,
    scheduleArchiveFollowUp,
    clearArchiveFollowUp,
  } = useTaskBoard({ conversation, route });

  // 2. SSE 流式传输
  const {
    streamConnected,
    openStream,
    abortStream,
    resetParseRetry,
    isReconnectAbort,
  } = useSseStream();

  // 3. 后台轮询调度
  const {
    shouldPoll,
    getGeneration,
    schedule,
    refresh,
    stopPolling,
  } = useConversationPolling({
    conversation,
    route,
    taskBoard,
    error,
    onApply: apply,
    onRefreshTaskBoard: refreshTaskBoard,
    onPollingEnded: scheduleArchiveFollowUp,
    onStopExtra: () => {
      clearArchiveFollowUp();
      abortStream();
    },
  });

  // 4. 单子任务业务操作（取消/停止、失败重试、人工确认）
  const {
    handleCancelTask,
    handleRetryTask,
    handleRespondInteraction,
  } = useSubtaskActions({
    conversation,
    route,
    taskBoard,
    refresh,
    schedule,
  });

  function retryTarget(message) {
    return (
      conversation.value?.messages?.find(
        (item) => item.requestId === message.requestId && item.role === 'user'
      ) || message
    );
  }

  async function getMessageList() {
    const uid = route.query.conversation;
    if (!uid) {
      console.warn('会话 ID 不存在');
      return;
    }
    try {
      const res = await agentConversationById({ id: uid, showLoading: false });
      conversation.value = res || {};
      await refreshTaskBoard(uid);
      void scrollToEnd();
    } catch (err) {
      console.error('获取对话详情失败:', err);
    }
  }

  function ensureAssistantReply(requestId, body) {
    const oldMessages = conversation.value.messages ?? [];
    const replyIndex = oldMessages.findIndex(
      (msg) => msg.role === 'assistant' && msg.requestId === requestId
    );
    if (replyIndex !== -1) {
      return { messages: oldMessages, replyIndex };
    }
    const newReply = {
      id: `stream-${requestId}`,
      role: 'assistant',
      content: '',
      requestId,
      agentId: body.agentId || null,
      taskSessionId: null,
      tasks: [],
      modelName: body.modelName,
      status: 'pending',
    };
    const nextMessages = [...oldMessages, newReply];
    conversation.value = { ...conversation.value, messages: nextMessages };
    return { messages: nextMessages, replyIndex: nextMessages.length - 1 };
  }

  function resetInputState(retryMessage) {
    if (retryMessage) return;
    input.value = '';
    picker.value = false;
    pendingSend.value = null;
    if (currentAgent?.value) {
      currentAgent.value = { ...EMPTY_AGENT };
    }
  }

  function handleSSEEvent(eventType, data, body, retryMessage, id) {
    if (!data || typeof data !== 'object') return;

    if (eventType === 'accepted') {
      apply(data);
      resetInputState(retryMessage);
      void scrollToEnd();
      return;
    }

    if (eventType === 'tool_status') {
      if (!data.request_id || data.request_id === body.requestId) {
        activeToolLabel.value =
          data.status === 'running' ? (data.label || '正在调用工具') : '';
      }
      return;
    }

    if (eventType === 'task_dispatched') {
      if (!data.request_id || data.request_id === body.requestId) {
        const { messages, replyIndex } = ensureAssistantReply(body.requestId, body);
        const updatedMessages = messages.map((msg, idx) => {
          if (idx !== replyIndex) return msg;
          const existingTasks = Array.isArray(msg.tasks) ? [...msg.tasks] : [];
          if (!existingTasks.some((t) => t.id === data.task_id)) {
            existingTasks.push({
              id: data.task_id,
              agentId: data.agent_id,
              title: data.title || '子智能体任务',
              status: data.status || 'running',
              currentStage: null,
              stageResults: [],
              events: [],
            });
          }
          return { ...msg, tasks: existingTasks };
        });
        conversation.value = { ...conversation.value, messages: updatedMessages };
        void refreshTaskBoard(id);
        void scrollToEnd();
      }
      return;
    }

    if (eventType === 'complete') {
      activeToolLabel.value = '';
      apply(data);
      resetInputState(retryMessage);
      void refreshTaskBoard(id);
      schedule();
      void scrollToEnd();
      return;
    }

    if (eventType === 'error') {
      activeToolLabel.value = '';
      if (data.message) {
        alertMessage(data.message);
      }
      return;
    }

    if (eventType === 'delta' || (!eventType && typeof data.text === 'string')) {
      if (data.request_id && data.request_id !== body.requestId) {
        return;
      }
      const { messages, replyIndex } = ensureAssistantReply(body.requestId, body);
      const updatedMessages = messages.map((msg, idx) => {
        if (idx !== replyIndex) return msg;
        return { ...msg, content: (msg.content || '') + (data.text || '') };
      });
      conversation.value = { ...conversation.value, messages: updatedMessages };
      void scrollToEnd();
    }
  }

  function buildRequestBody(retryMessage, imgPath) {
    if (retryMessage) {
      return {
        requestId: retryMessage.requestId,
        content: retryMessage.content,
        agentId: retryMessage.agentId || null,
        modelName: retryMessage.modelName,
        filePath: retryMessage.filePath || '',
        webSearchEnabled: Boolean(retryMessage.webSearchEnabled),
      };
    }
    const uploadedImage = imgPath || chatInputBarRef.value?.getImages() || '';
    const selectedAgentCode = currentAgent.value?.modelCode || null;
    const trimmed = (input.value || '').trim();
    return {
      content: uploadedImage && !trimmed ? '新会话' : input.value,
      agentId: selectedAgentCode,
      modelName: currenBigModel.value.modelName,
      webSearchEnabled: selectedAgentCode ? false : isWebActive.value,
      requestId: uuidv4(),
      filePath: uploadedImage,
    };
  }

  function appendUserMessage(body) {
    const oldMessages = conversation.value.messages ?? [];
    conversation.value = {
      ...conversation.value,
      messages: [
        ...oldMessages,
        {
          id: `user-${Date.now()}`,
          role: 'user',
          content: body.content,
          agentId: body.agentId || null,
          requestId: body.requestId,
          modelName: body.modelName,
          filePath: body.filePath || '',
        },
      ],
    };
  }

  async function send(retryMessage, isReconnect = false, imgPath) {
    if (!isReconnect) {
      if (isSending.value) return;
      const hasImage = Boolean(imgPath || chatInputBarRef.value?.getImages());
      if (!retryMessage && !hasImage && !String(input.value || '').trim()) {
        return;
      }
      busy.value = true;
      isSupervisorReplying.value = true;
      activeToolLabel.value = '';
      error.value = '';
      stopPolling();
      resetParseRetry();
    }
    const current = getGeneration();
    try {
      const body = buildRequestBody(retryMessage, imgPath);
      if (!retryMessage) {
        appendUserMessage(body);
        loading.value = false;
        input.value = '';
        chatInputBarRef.value?.clearImages();
        void scrollToEnd();
        if (currentAgent?.value) {
          currentAgent.value = { ...EMPTY_AGENT };
        }
      }
      const id = conversation.value?.id || route.query.conversation;
      loadingChat.value = true;

      await openStream({
        conversationId: id,
        body,
        onOpen: () => {
          loadingChat.value = false;
        },
        onEvent: (eventType, data) => {
          handleSSEEvent(eventType, data, body, retryMessage, id);
        },
        onDone: async () => {
          if (current === getGeneration()) {
            busy.value = false;
            isSupervisorReplying.value = false;
            activeToolLabel.value = '';
          }
          await refresh(current);
        },
        onClose: () => {
          loadingChat.value = false;
          if (current === getGeneration()) {
            busy.value = false;
            isSupervisorReplying.value = false;
            activeToolLabel.value = '';
          }
        },
        onParseRetry: () => {
          setTimeout(() => {
            const msgs = conversation.value.messages ?? [];
            conversation.value = {
              ...conversation.value,
              messages: msgs.filter((m) => m.requestId !== body.requestId),
            };
            void send(body, true);
          }, 2000);
        },
        onParseExhausted: () => {
          void refresh(current);
        },
      });
    } catch (reason) {
      loadingChat.value = false;
      if (isReconnectAbort(reason)) return;
      if (current === getGeneration()) {
        activeToolLabel.value = '';
        error.value = reason?.message || String(reason);
        await refresh(current);
        if (current === getGeneration() && shouldPoll.value) {
          schedule();
        }
      }
    } finally {
      loadingChat.value = false;
      if (current === getGeneration()) {
        busy.value = false;
        isSupervisorReplying.value = false;
        activeToolLabel.value = '';
      }
    }
  }

  async function stopChat() {
    const conversationId = conversation.value?.id || route.query.conversation;
    if (!conversationId || !isSending.value) return;
    try {
      await modalConfirm({
        title: '确认停止',
        message: '确定要停止当前主智能体回复吗？后台子任务不会受影响。',
        confirmButtonText: '确定',
        cancelButtonText: '取消',
      });
    } catch {
      return;
    }
    try {
      abortStream();
      await agentStop(conversationId);
      streamConnected.value = false;
      busy.value = false;
      isSupervisorReplying.value = false;
      activeToolLabel.value = '';
      await getMessageList();
      schedule();
    } catch (err) {
      console.error('停止主智能体生成失败:', err);
      streamConnected.value = false;
      busy.value = false;
      isSupervisorReplying.value = false;
    }
  }

  const handleInputSendText = () => {
    void send();
  };

  return {
    conversation,
    taskBoard,
    workspaceFiles,
    tasks,
    taskMetaMap,
    boardCounts,
    activeToolLabel,
    loadingChat,
    streamConnected,
    placeholder,
    isSending,
    isSupervisorReplying,
    busy,
    messageList,
    pendingSend,
    picker,
    error,
    generating,
    shouldPoll,
    stopPolling,
    getMessageList,
    refresh,
    refreshTaskBoard,
    send,
    stopChat,
    retryTarget,
    handleInputSendText,
    handleCancelTask,
    handleRetryTask,
    handleRespondInteraction,
    scrollToEnd,
    schedule,
  };
}
