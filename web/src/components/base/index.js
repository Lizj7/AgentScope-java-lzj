/* 弹窗 */
import HzPopup from "./HzPopup/HzPopup.js";
/* 下拉+树 */
import HzScopeMulti from "./HzScopeMulti/HzScopeMulti.vue";
/* 通用搜索条 */
import HzSearchBar from "./HzSearchBar/HzSearchBar.vue";
/* 穿梭框(树型) */
import HzTransferTree from "./HzTransferTree/HzTransferTree.vue";
// 文档跳转
import HzDocLink from "./HzDocLink/index.vue";

const components = [
  HzPopup,
  HzScopeMulti,
  HzSearchBar,
  HzTransferTree,
  HzDocLink,
];

export default {
  install(app) {
    components.forEach((component) => {
      // Vue3组件注册方式
      app.component(component.name, component);
    });
  },
};
