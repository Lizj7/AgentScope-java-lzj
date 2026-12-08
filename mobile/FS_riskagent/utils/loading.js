import { createVNode, render, cloneVNode } from "vue";
import Loading from "../component/Loading.vue";
export default {
  install(app) {
    const weakMap = new WeakMap();
    const VNode = createVNode(Loading);
    app.directive("fs-loading", {
      mounted(el, arg) {
        if (weakMap.get(el)) return;
        weakMap.set(el, window.getComputedStyle(el).position);
        const oldPosition = weakMap.get(el);
        if (oldPosition !== "absolute" && oldPosition !== "relative") {
          el.style.position = "relative";
        }
        const newVNode = cloneVNode(VNode);
        newVNode.props = arg.value;
        render(newVNode, el);

        if (arg && arg.value.show) {
          newVNode.component?.exposed.showLoading();
        } else {
          newVNode.component?.exposed.hideLoading();
        }
      },
      updated(el, arg) {
        const oldPosition = weakMap.get(el);
        if (oldPosition !== "absolute" && oldPosition !== "relative") {
          el.style.position = "relative";
        }
        const newVNode = cloneVNode(VNode);
        newVNode.props = arg.value;
        render(newVNode, el);
        if (arg && arg.value.show) {
          newVNode.component?.exposed.showLoading();
        } else {
          newVNode.component?.exposed.hideLoading();
        }
      },
    });
  },
};
