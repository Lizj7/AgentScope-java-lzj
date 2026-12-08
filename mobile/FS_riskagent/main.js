import { createApp } from "vue";
import { createPinia } from "pinia";
import { Lazyload } from "vant";
import { ElImage, ElSteps, ElStep } from "element-plus";
import piniaPluginPersistedstate from "pinia-plugin-persistedstate"; //引入持久化插件
import router from "./router";
import EnableScroll from "./directives/enableScroll";
import Loading from "./utils/loading";
import { tt_import_common_js, tt_auth_js_sdk } from "@/common/utils/toolJS/JS_SDK_API";
import { getHashUrlParams, isMobile } from "./utils/tools";
import App from "./App.vue";
import "md-editor-v3/lib/style.css";
import "element-plus/dist/index.css";
const { showConsole } = getHashUrlParams();
const pinia = createPinia();
pinia.use(piniaPluginPersistedstate);
const app = createApp(App);
document.title = "风险排查智能体";
if (showConsole) {
  new window.VConsole();
}
app.use(router);
app.use(pinia);
app.use(Loading);
app.use(Lazyload);
app.use(ElImage);
app.use(ElSteps);
app.use(ElStep);
app.directive("enable-scroll", EnableScroll);
(async function () {
  if (isMobile()) {
    await tt_auth_js_sdk("FS_riskagent");
    tt_import_common_js({ moduleName: "FS_riskagent" });
  }
  app.mount("#app");
})();
