import { defineStore, storeToRefs } from "pinia";
export const useAppData = defineStore("AppData", {
  state: () => ({
    appMap: "fs", // fs：飞书 hyl：老杭易联
    hxzAppId: "", // appid
    pageHeaderHeight: 0, // 页面头部高度
    footerToolsHeight: 0, // 页面底部高度
    pageScrollPosition: {}, //记录路由离开页面滚动条信息
  }),

  persist: {
    key: "AppData",
    pick: ["appMap", "pageHeaderHeight", "pageScrollPosition"],
  },
});
