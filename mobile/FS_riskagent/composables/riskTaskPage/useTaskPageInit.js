import { useRoute, useRouter } from 'vue-router';
import { ref, watch, nextTick } from 'vue';
import useAgentStore from '@/pages/FS_riskagent/store/agent';

const EMPTY_AGENT = { modelName: '请选择智能体', modelCode: '' };

/**
 * 页面初始化：新会话/历史会话分支处理、路由监听
 */
export function useTaskPageInit(options) {
  const {
    loading,
    conversation,
    input,
    currenBigModel,
    currentAgent,
    isWebActive,
    chatInputBarRef,
    getMessageList,
    send,
    schedule,
    stopPolling,
    taskBoard,
    workspaceFiles,
    selectedTaskId,
  } = options;

  const route = useRoute();
  const router = useRouter();
  const agentStore = useAgentStore();

  const agents = ref([]);

  // 加载智能体列表
  const loadAgents = async () => {
    await agentStore.loadAgentDataOnce();
    agents.value = agentStore.agentListData.map((item) => ({
      ...item,
      text: item.name,
      value: item.id,
    }));
  };

  const setInputFromRoute = () => {
    input.value = route.query.content || '';
  };

  const setModelFromRoute = () => {
    if (!route.query.modelName) return;
    currenBigModel.value = {
      modelName: route.query.modelName,
      modelCode: route.query.modelName,
    };
    nextTick(() => chatInputBarRef.value?.setModel?.(route.query.modelName));
  };

  const setWebSearchFromRoute = () => {
    isWebActive.value =
      route.query.webSearchEnabled === 'true' || route.query.webSearchEnabled === true;
  };

  const setAgentFromRoute = () => {
    const agentId = route.query.agentId;
    if (!agentId) {
      currentAgent.value = { ...EMPTY_AGENT };
      return;
    }
    currentAgent.value = {
      modelCode: agentId,
      modelName: agents.value.find((item) => item.id === agentId)?.name || agentId,
    };
  };

  const initConversation = () => {
    conversation.value = {
      ...conversation.value,
      id: route.query.conversation,
      title: route.query.content || '新对话',
      messages: [],
      filePath: route.query.images ? route.query.images : null,
    };
  };

  const cleanRouteQuery = () => {
    router.replace({
      path: route.path,
      query: { ...route.query, isNewChat: undefined },
    });
  };

  // 新会话：从路由参数初始化并自动发送
  const initNewChat = () => {
    setInputFromRoute();
    setModelFromRoute();
    setWebSearchFromRoute();
    setAgentFromRoute();
    initConversation();
    cleanRouteQuery();
    void send(null, null, route.query.images);
  };

  // 历史会话：加载消息列表与子任务看板，后台子任务运行不锁定输入栏
  const initHistoryChat = async () => {
    currentAgent.value = { ...EMPTY_AGENT };
    await getMessageList();
    schedule();
    loading.value = false;
  };

  // 切换对话
  const switchConversation = async () => {
    stopPolling?.();
    loading.value = true;
    conversation.value = {};
    if (taskBoard) taskBoard.value = null;
    if (workspaceFiles) workspaceFiles.value = [];
    if (selectedTaskId) selectedTaskId.value = '';
    currentAgent.value = { ...EMPTY_AGENT };
    await getMessageList();
    schedule();
    loading.value = false;
  };

  watch(
    () => route.query.conversation,
    (newId, oldId) => {
      if (newId && newId !== oldId && !route.query.isNewChat) {
        void switchConversation();
      }
    }
  );

  return { agents, loadAgents, initNewChat, initHistoryChat };
}
