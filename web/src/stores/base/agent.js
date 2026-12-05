import { defineStore } from "pinia";

const useAgentStore = defineStore("agent", {
  state: () => ({
    isNewChat: false,
    chatHistoryId: "",
    conversations: [],
    isMainLoad: false,
    historyTab: "active", // 'active' | 'archived'
    historyRefreshTick: 0,
  }),
  getters: {},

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
    setHistoryTab(tab) {
      this.historyTab = tab === "archived" ? "archived" : "active";
    },
    triggerHistoryRefresh() {
      this.historyRefreshTick += 1;
    },
  },
});

export default useAgentStore;
