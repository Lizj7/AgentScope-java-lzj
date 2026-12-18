const originalTitle = document.title;
function createTitleGuard(router) {
  router.beforeEach((to, from, next) => {
    const { title } = to.meta;

    if (typeof title === "undefined") {
      // console.warn(`[Vue Router Title Warning] 当前路由 "${to.path}" 缺少 "meta.title" 的配置.`);
      throw new Error(`当前路由 "${to.path}" 必须定义 "meta.title"`);
    }
    document.title = title || originalTitle;

    next();
  });
}
export default createTitleGuard;
