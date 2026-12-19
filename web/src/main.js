import { createApp } from "vue";
import { createPinia } from "pinia";
import App from "./App.vue";
import router from "./router";
// [LOCAL-DEV] 暂注释行内埋点私有包，回内网时恢复
// import { init } from "@hedwig/browser";
/**
 * 引入elementUI
 */
import { useElement } from "@/components/elementPlus";
import "element-plus/theme-chalk/dark/css-vars.css";
import "@/styles/base/app.scss";
import * as ElementPlusIconsVue from "@element-plus/icons-vue";
import hwz from "./utils/hz.js";
import HZBase from "./components/base/index";
import HzPopup from "@/components/base/HzPopup/HzPopup";
import "./plugin/judgeSystem/judgeSystem";
/**
 * px转rem rem适配
 */
import "./plugin/flexible/flexible";
import vueHighlightJS from "./plugin/highlight/highlight";

import directive from "./directive";
import { setApp } from "@/appInstance";

/**
 * 基础组件
 */
import hwzComponents from "./hwzVue";

/* [LOCAL-DEV] 本地无行内埋点服务，暂注释 initHedwig，回内网恢复
function initHedwig() {
  if (!window.webosAPI) {
    if (
      !sessionStorage.getItem("appId") ||
      !sessionStorage.getItem("operationId")
    ) {
      if (!sessionStorage.getItem("appId")) {
        console.error("暂无appId,请配置");
      }
      if (!sessionStorage.getItem("operationId")) {
        console.error("暂无operationId,请配置");
      }
      return;
    }

    const HedwigInstance = init({
      appIndex: sessionStorage.getItem("appId"),
      trackerType: "0",
      trackerId: sessionStorage.getItem("operationId"),
      environment: "test",
      useImgUpload: true,
      isInternet: false,
      backUserId() {
        return localStorage.getItem("token");
      },
      clientType: "",
      appVersion: "1.0.0",
      appKey: "SUBSYS_MANAGE_WEBIN",
      distinctId: "18ef0046e6d581",
      appPlatform: "1",
    });

    console.log("初始化埋点------", HedwigInstance);
  }
}
initHedwig();
*/

const pinia = createPinia();
const app = createApp(App);
setApp(app);

console.log("执行到此");
app.use(pinia);

app.use(router);
app.use(hwz);
app.use(HZBase);
app.use(vueHighlightJS);
app.config.globalProperties.HzPopup = HzPopup;

app.use(directive);

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component);
}

useElement(app);
app.use(hwzComponents);

app.mount("#app");

export default app;
