import { defineStore } from "pinia";
import { agentList, agentWhiteList } from "@/pages/FS_riskagent/apis/agent";

const useAgentStore = defineStore("agent", {
  state: () => ({
    isNewChat: false,
    chatHistoryId: '',
    conversations: [],
    isMainLoad: false,
    // 应用级缓存：只在启动时加载一次，路由切换不重复请求
    agentListData: [],        // 智能体列表（原始格式）
    agentListLoaded: false,   // 是否已加载
    hotTopicsData: [],        // 热点话题列表
    hotTopicsLoaded: false,   // 是否已加载
  }),
  getters: {
    // 转换为下拉组件所需的 { text, value } 格式
    agentSelectList: (state) =>
      state.agentListData.map((item) => ({ text: item.name, value: item.id })),
  },
  actions: {
    setIsNewChat(data) {
      this.isNewChat = data;
    },
    setChatHistoryId(data) {
      this.chatHistoryId = data;
    },
    setConversations(data) {
      this.conversations = data;
    },
    setMainLoad(data) {
      this.isMainLoad = data;
    },
    // 应用启动时加载一次智能体列表和热点话题，已加载则跳过
    async loadAgentDataOnce() {
      const tasks = [];
      if (!this.agentListLoaded) {
        tasks.push(
          agentList().then((res) => {
            this.agentListData = res.result || [];
            this.agentListLoaded = true;
          }).catch((err) => {
            console.error('加载智能体列表失败:', err);
          })
        );
      }
      if (!this.hotTopicsLoaded) {
        tasks.push(
          agentWhiteList().then((res) => {
            const list = (res.result?.data || []).find(
              (item) => item.hotMsgTypeCode === 'securities'
            )?.list?.slice(0, 6) || [];
            this.hotTopicsData = list.map((item) => ({
              name: item.title + item.desc,
              value: item.code,
            }));
            this.hotTopicsLoaded = true;
          }).catch((err) => {
            console.error('加载热点话题失败:', err);
          })
        );
      }
      if (tasks.length > 0) {
        await Promise.allSettled(tasks);
      }
    },
  },
});

export default useAgentStore;
