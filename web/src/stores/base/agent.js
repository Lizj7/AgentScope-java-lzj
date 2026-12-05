import { defineStore } from "pinia";

const useAgentStore = defineStore("agent", {
  state: () => ({
    isNewChat:false,
    chatHistoryId:'',
    conversations:[],
    isMainLoad: false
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
    }
  },
});

export default useAgentStore;