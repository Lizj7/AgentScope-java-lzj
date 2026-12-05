import { getActivePinia } from "pinia";
import appStore from "./base/app";
import userStore from "./base/user";
import agentStore from "./base/agent";

const useAppStore = () => appStore();
const useUserStore = () => {
  try {
    return userStore();
  } catch (error) {
    console.error("Pinia未正确初始化，请确保在Vue组件内使用store");
    return userStore(getActivePinia?.());
  }
};
const useAgentStore = () => agentStore();
// 兼容性导出方案：同时支持命名导出和默认导出
export default {
  useAppStore,
  useUserStore,
  useAgentStore
};

export { useAppStore, useUserStore,useAgentStore };
