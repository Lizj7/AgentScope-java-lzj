// stores/user.ts
import { defineStore } from "pinia";
import router from '@/router'
import useUserStore from "@/stores/base/user";
import { findByAppNoAndRoles, getSelectMap, findButtonsByRoles } from '@/apis/common'

let rebuildMenu = [];
/**
 * 过滤出叶子菜单，只有叶子菜单需要配置路由
 * @param menu 菜单
 * */
let firstMenuId = null;
let firstMenuName = null;
function handleRebuildMenu(menu) {
  menu.forEach((item) => {
    if (item.menuType === 1) {
      firstMenuId = item.id;
      firstMenuName = item.name;
    }
    if (item.isLeaf === "1" && item.routerName) {
      item.firstMenuId = firstMenuId; // 一级菜单id
      item.firstMenuName = firstMenuName; // 一级菜单名称
      rebuildMenu.push(item);
    }
    if (item.children && item.children.length > 0) {
      handleRebuildMenu(item.children);
    }
  });
}

const useAppStore = defineStore("app", {
  // 内部状态定义
  state: () => ({
    fullscreen: "n", //是否全屏
    noshadow: false, //hz-main-content是否需要阴影 默认需要
    tagNavList: [], // tagnav标签
    cacheList: ["WelcomeIndex", "AgentTask"], // keep-alive的组件name
    exclude: [], // 清除缓存
    menuShowType: "0", //菜单展示样式，0-内部下拉  1-右侧展开  2-右侧面板展开
    themeMode: "light", // light-亮色 dark-深色 auto-自动
    navMode: "2", //导航模式
    activeTag: "1", //目前激活标签
    firstMenuId: "", // 当前一级菜单id
    menus: [],
    outPathObj: null,
    btnsLimit: [], //按钮权限
    btnsLimitV3: {}, //新版本按钮权限
    manualLinkOutlineList: {},
  }),
  /**
   * 计算属性定义
   */
  getters: {},

  actions: {
    // 设置是否全屏
    setFullscreen(data) {
      this.fullscreen = data;
    },
    // 设置hz-main-content是否需要阴影
    setNoshadow(data) {
      this.noshadow = data;
    },
    setTagNavList(payload) {
      this.tagNavList = payload;
    },
    setMenus(menu) {
      this.menus = menu;
    },
    setBtnsLimit(data) {
      rebuildMenu = [];
      this.btnsLimit = data;
    },
    setBtnsLimitV3(data) {
      this.btnsLimitV3 = data;
    },
    setOutPathObj(data) {
      this.outPathObj = data;
    },
    tagNavChange(view) {
      this.setTagNavList(view);
      this.setCacheList(view);
    },
    setCacheList(list) {
      this.cacheList = list
        .filter((item) => {
          const meta = item.meta;
          return meta;
        })
        .map((tag) => {
          return tag.name;
        })
        .concat(["WelcomeIndex"]);
    },
    setExclude(data) {
      this.exclude = data;
    },
    setTheme(data) {
      this.themeMode = data;
      localStorage.setItem("theme", data);
    },
    setNavMode(data) {
      this.navMode = data;
      localStorage.setItem("navMode", data);
    },
    setActiveTag(data) {
      this.activeTag = data;
      sessionStorage.setItem("activeTag", data);
    },
    setFirstMenuId(data) {
      this.firstMenuId = data;
    },
    getMenusList() {
      return new Promise((resolve, reject) => {
        // [LOCAL-DEV] 本地开发无行内菜单接口，注入核心平台页面静态菜单
        if (import.meta.env.VITE_LOCAL_BYPASS === "true") {
          const localMenus = [
            {
              id: "local-root-agent",
              menuId: "local-root-agent",
              name: "智能体平台",
              menuType: 1,
              isLeaf: "0",
              path: "/agentTask",
              children: [
                {
                  id: "local-agent-task",
                  menuId: "local-agent-task",
                  name: "智能体任务",
                  menuType: 2,
                  isLeaf: "1",
                  hideInTagNav: "0",
                  path: "/agentTask",
                  routerName: "AgentTask",
                  component: "agentTask/index",
                  children: [],
                },
                {
                  id: "local-agents-view",
                  menuId: "local-agents-view",
                  name: "智能体管理",
                  menuType: 2,
                  isLeaf: "1",
                  hideInTagNav: "0",
                  path: "/agentsView",
                  routerName: "AgentsView",
                  component: "agentsView/index",
                  children: [],
                },
                {
                  id: "local-skill-workbench",
                  menuId: "local-skill-workbench",
                  name: "SKILL 工作台",
                  menuType: 2,
                  isLeaf: "1",
                  hideInTagNav: "0",
                  path: "/skillWorkbench",
                  routerName: "SkillWorkbench",
                  component: "skillWorkbench/index",
                  children: [],
                },
                {
                  id: "local-skill-library",
                  menuId: "local-skill-library",
                  name: "SKILL 库",
                  menuType: 2,
                  isLeaf: "1",
                  hideInTagNav: "0",
                  path: "/skillLibrary",
                  routerName: "SkillLibrary",
                  component: "skillWorkbench/library",
                  children: [],
                },
                {
                  id: "local-mcp-manage",
                  menuId: "local-mcp-manage",
                  name: "MCP 服务管理",
                  menuType: 2,
                  isLeaf: "1",
                  hideInTagNav: "0",
                  path: "/mcpManage",
                  routerName: "McpManage",
                  component: "mcpManage/McpServersView",
                  children: [],
                },
              ],
            },
          ];
          this.setMenus(localMenus);
          this.rolesChange(localMenus);
          resolve(localMenus);
          return;
        }
        const UserStore = useUserStore();
        const data = {
          appName: "risk-agent",
          operNo: UserStore.$state.userInfo.operNo,
        }
        findByAppNoAndRoles(data)
          .then((res) => {
            console.log(res)
            const children = (res && res.children) || [];
            const index = []
            this.setMenus([...index, ...children]);
            this.rolesChange(children)
            // 菜单为空也是合法状态，不应 reject 导致路由守卫卡死白屏
            resolve([...index, ...children]);
          })
          .catch((e) => {
            console.error("获取菜单失败:", e);
            if (e?.response?.status === 400) {
              router.replace('/login');
              return;
            }
            reject(e);
          });
      });
    },
    getBtnsLimit() {
      return new Promise(async (resolve, reject) => {
        // 实际项目中通过接口按钮权限信息方式
        const UserStore = useUserStore();
        findButtonsByRoles({
          operNo: UserStore.$state.userInfo.operNo,
          appName: "risk-agent"
        })
          .then(async (res) => {
            await this.setBtnsLimit(Object.keys(res) || []);
            await this.setBtnsLimitV3(res || {});
            resolve();
          })
          .catch((err) => {
            reject();
          });
      });
    },
    rolesChange(menu) {
      return new Promise((resolve) => {
        console.log(menu)
        const m = [...menu];
        handleRebuildMenu(m);
        const asyncRoutes = [
          {
            path: "/hzbank",
            name: "Hzbank",
            component: () => import("@/components/layout/LayoutContainer.vue"),
            meta: {
              title: "杭州银行",
            },
            children: [],
          },
        ];

        for (const item of rebuildMenu) {
          const ids = [],
            children = item.children || [];
          // 权限菜单id
          children.forEach((ii) => {
            ids.push(ii.id);
          });
          const route = {
            path: item.path,
            name: item.routerName,
            // 构建时 Vite 将所有 views 目录下的 .vue 文件生成分包，
            // 运行时通过 glob 映射按名称取对应模块，避免直接 import("/src/...") 绕过 base 且生产环境请求源文件
            component: async () => {
              const modules = import.meta.glob("../../views/**/*.vue");
              const key = `../../views/${item.component}.vue`;
              console.log('keys', Object.keys(modules));
              const loader = modules[key];
              if (!loader) {
                console.error("未找到动态路由组件, 回退到404:", key);
                return import("@/views/error/404.vue");
              }
              try {
                
                return await loader();
              } catch (err) {
                console.error("动态加载路由组件失败:", err);
                return import("@/views/error/404.vue");
              }
            },
            meta: {
              title: item.name,
              permission: ids,
              firstMenuId: item.firstMenuId,
              menuId: item.menuId,
            },
            children: [],
          };
          asyncRoutes[0].children.push(route);
        }

        // 404路由
        const notFoundRoute = {
          path: "/:pathMatch(.*)*",
          name: "Notfound",
          redirect: "/error/404",
        };
        
        // 逐个注册动态路由（addRoute 传入数组会被静默忽略，必须传路由对象）
        asyncRoutes.forEach((i) => {
          router.addRoute(i);
        });

        router.addRoute(notFoundRoute);
        console.log(asyncRoutes)
        resolve(asyncRoutes);
      });
    },
    getOutPath() {
      return new Promise((resolve) => {
        // getSelectMap({ topSorts: "CREDIT_0026" })
        //   .then(async (res) => {
        //     await this.setOutPathObj(res || {});
        //   })
        //   .finally(() => {
        resolve();
        //   });
      });
    },

  },
});

export default useAppStore;
