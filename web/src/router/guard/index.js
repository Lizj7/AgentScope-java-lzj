import createTitleGuard from "./title.js";
import createThroughGuard from "./through.js";

function setupRouterGuard(router) {
  createTitleGuard(router);
  createThroughGuard(router);
}
export default setupRouterGuard;
