import { getUrlParams } from "@/utils/index";

function createThroughGuard(router) {
  router.beforeEach((to, from, next) => {
    const params = getUrlParams(to.path);
    if (params.token) {
      alert(`请在此 ${to.path} 定义详细解析token hook`);
    }
    next();
  });
}
export default createThroughGuard;
