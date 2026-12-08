import { createRouter, createWebHistory } from "vue-router";
import setupRouterGuard from "./guard";
import { ElMessage } from "element-plus";
import { setToken, getToken, hasPermission } from "@/utils/auth";
import useAppStore from "stores/base/app";
import useUserStore from "stores/base/user";
/* 外部路由 */
import guarantee from './modules/guaranteeContract/index';
/**
 * 路由页面导入规范
 * 1、使用() => import()导入页面 => 按需加载
 * 2、适当使用\/\* webpackChunkName: "home1" *\/\ 进行模块划分  防止构建产物出现大文件js
 */
const routes = [
  // {
  //   path: "/",
  //   redirect: "/welcome",
  // },
  {
    path: "/login",
    name: "Login",
    meta: {
      title: "登录",
    },
    component: () =>
      import(/* webpackChunkName: "home" */ "views/login/index.vue"),
  },
  {
    path: "/",
    name: "",
    redirect: "/agentTask",
    component: () => import("@/router/layout"),
    children: [
      {
        path: "/welcome/index",
        name: "WelcomeIndex",
        component: () => import("@/views/welcome/index.vue"),
        meta: {
          title: "首页",
        },
      },
      {
        path: "/HwzIframePage",
        name: "HwzIframePage",
        component: () => import("@/hwzVue/HwzIframePage/composition/index.vue"), //组合
        // component: () => import("@/hwzVue/HwzIframePage/options/index.vue"), //选项式
        meta: {
          title: "外链页面",
        },
      },
      ...guarantee,
    ],
  },
];

const router = createRouter({
  history: createWebHistory(import.meta.env.VITE_APP_STATIC),
  routes,
});


// setupRouterGuard(router);
const LOGIN_PAGE_NAME = "Login";
router.beforeEach(async (to, from, next) => {
  // 记录上个页面最后停留位置
  const $content = document.querySelector("#HZMain");
  const scrollTop = $content ? $content.scrollTop : 0;
  from.meta.scrollTop = scrollTop;

  /**
   * 判断hz-main-content是否需要阴影 start
   */
  const AppStore = useAppStore();
  const UserStore = useUserStore();
  if (to.meta.noshadow) {
    AppStore.setNoshadow(true);
  } else {
    AppStore.setNoshadow(false);
  }
  /**
   * 判断hz-main-content是否需要阴影 end
   */
  /**
   * 标题 start
   */
  document.title = to.meta.title ? to.meta.title : document.title;
  /**
   * 标题 end
   */
  // 是否登陆判断
  const localBypass = import.meta.env.VITE_LOCAL_BYPASS === "true";
  let token = getToken();
  if (!token && localBypass) {
    // Base64 payload: {"user_name":"local-dev"}，兼容后端 AuthJetInterceptor JWT 解析
    token = "eyJhbGciOiJub25lIn0.eyJ1c2VyX25hbWUiOiJsb2NhbC1kZXYifQ.local";
    setToken(token);
    UserStore.setToken(token);
  }
  if (token) {
    if (localBypass && (to.path === "/" || to.name === LOGIN_PAGE_NAME)) {
      if (!UserStore.$state.hasGetInfo) {
        try {
          await UserStore.getUserInfo();
          await AppStore.getMenusList();
          await UserStore.getAppName();
        } catch (e) {
          console.error("本地模式路由守卫初始化失败:", e);
        }
      }
      next({ path: "/agentTask", replace: true });
      return;
    }
    if (to.name === LOGIN_PAGE_NAME) {
      //每次进入登陆页都需要强制重新登陆一次
      next();
    } else if (UserStore.$state.hasGetInfo) {
      const role = "";
      hasPermission(role, to)
        ? next()
        : next({ replace: true, name: "Error_403" });
    } else {
      try {
        await UserStore.getUserInfo();
        await AppStore.getMenusList();
        // await AppStore.getBtnsLimit();
        await UserStore.getAppName();
        // await AppStore.getOutPath();
      } catch (e) {
        console.error("路由守卫初始化失败:", e);
      }
      if (UserStore.$state.hasGetInfo) {
        // 刷新场景修复：初始导航在动态路由注册前已解析过一次（此时 /agentTask 等
        // 动态路由尚不存在，被判定为无匹配）。next() 放行后 Vue Router 不会重新
        // 解析初始 URL，导致 <router-view> 渲染为空注释节点（白屏）。
        // 这里用 router.replace(to.fullPath) 强制基于新路由表重新导航一次。
        // 二次进入守卫时 hasGetInfo=true 走上方分支直接 next()，不会死循环。
        if (hasPermission(UserStore.$state.role, to)) {
          next(false);
          router.replace(to.fullPath).catch(() => {});
        } else {
          next({
            replace: true,
            name: "Error_403",
          });
        }
      } else {
        setToken("");
        UserStore.setToken("");
        next({ name: LOGIN_PAGE_NAME });
      }
    }
  } else {
    to.name === LOGIN_PAGE_NAME ? next() : next({ name: LOGIN_PAGE_NAME });
  }
});

export default router;
