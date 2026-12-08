import { createRouter, createWebHashHistory } from "vue-router";
const routes = [
  {
    name: "riskScreening",
    path: "/FS_riskagent/riskScreening",
    component: () => import("../views/riskScreening/index.vue"),
    meta: { title: "", noCache: false, icon: "" },
  },
  {
    name: "riskTaskPage",
    path: "/FS_riskagent/riskTaskPage",
    component: () => import("../views/riskTaskPage/index.vue"),
    meta: { title: "", noCache: false, icon: "" },
  },
];
const router = createRouter({
  history: createWebHashHistory(),
  routes,
});

export default router;
