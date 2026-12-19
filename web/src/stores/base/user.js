// stores/user.ts
import { defineStore } from "pinia";
import { getToken, setToken, setSessionId } from "@/utils/auth";
import { getApp } from "@/appInstance";
import useAppStore from "@/stores/base/app";

import { getOperBaseInfo, getOperNoByToken } from '@/apis/common'

const useUserStore = defineStore("user", {
  // 内部状态定义
  state: () => ({
    token: getToken(),
    hasGetInfo: false,
    userInfo: {
      operName: "",
      operNo: "",
      nodeName: "",
      nodeCode: "",
      nodeNo: "",
    },
    sessionId: "",
    role: "",
    routes: [],
    appName: null,
    operNo: ''
  }),
  /**
   * 计算属性定义
   */
  getters: {},
  /**
   * 方法定义
   */
  actions: {
    setToken(token) {
      this.token = token;
      setToken(token);
    },
    setHasGetInfo(info) {
      this.hasGetInfo = info;
    },
    setUserInfo(userInfo) {
      this.userInfo = userInfo;
      const nodeSelect =
        userInfo && userInfo.nodeNo
          ? userInfo.nodeNo === userInfo.fatherNodeNo
          : true;
      // 通过中间模块同步获取 app 实例设置全局属性，避免循环依赖
      const app = getApp();
      app.config.globalProperties.$isAliasTopBank =
        (userInfo.nodeNo || "").startsWith("00") && !nodeSelect;
      app.config.globalProperties.$rootNodeNo = app.config.globalProperties
        .$isAliasTopBank
        ? "00000000"
        : userInfo.fatherNodeNo || undefined;
      app.config.globalProperties.$rootNodeName = app.config.globalProperties
        .$isAliasTopBank
        ? "杭州银行"
        : userInfo.fatherNodeName || undefined;
      app.config.globalProperties.$isNormalTopBank = (
        userInfo.nodeNo || ""
      ).startsWith("00");
      app.config.globalProperties.$rootNormalNodeNo =
        userInfo.fatherNodeNo || undefined;
      app.config.globalProperties.$rootNormalNodeName =
        userInfo.fatherNodeName || undefined;
      app.config.globalProperties.$userInfo = {
        ...(userInfo || {}),
        nodeSelect,
      };
      app.config.globalProperties.$role = userInfo.roleInfoMap || {};
    },
    setRole(role) {
      this.role = role;
    },
    setRouter(routes) {
      this.routes = routes;
    },
    setAppName(payload) {
      this.appName = payload;
    },
    setOperNo(payload) {
        this.operNo = payload;
    },
    getUserInfo() {
      return new Promise((resolve, reject) => {
        try {
          // [LOCAL-DEV] 本地开发无行内 SSO 鉴权服务，注入默认本地操作员信息
          if (import.meta.env.VITE_LOCAL_BYPASS === "true") {
            const localUser = {
              operNo: "local-dev",
              operName: "本地开发员",
              nodeNo: "000000",
              nodeCode: "000000",
              nodeName: "本地开发机构",
              fatherNodeNo: "000000",
              fatherNodeName: "本地开发机构",
              roleInfoMap: { admin: "本地管理员" },
            };
            this.setOperNo(localUser.operNo);
            this.setUserInfo(localUser);
            this.setRole("admin");
            this.setHasGetInfo(true);
            resolve(localUser);
            return;
          }
          // getSessionId().then((val) => {
          //   setSessionId(val);
          //   setInterval(
          //     () => {
          //       // operFlowDetail({modNo: 1}).then(()=>{});
          //     },
          //     1000 * 20 * 60,
          //   );
          // });
          getOperBaseInfo({ operNo: this.operNo })
            .then(async (res = {}) => {
              const userInfo = res;
              this.setUserInfo(userInfo);
              this.setRole("admin");
              this.setHasGetInfo(true);
              const AppStore = useAppStore();
              // const m = AppStore.$state.menus;
              // AppStore.rolesChange(m);
              resolve(userInfo);
            })
            .catch(() => {
              this.setHasGetInfo(false);
              resolve(false);
            });
        } catch (e) {
          reject(e);
        }
      });
    },
    getAppName() {
      return new Promise(async (resolve) => {
        this.setAppName(import.meta.env.VITE_APP_APPNAME);
        resolve();
      });
    },
    getOperNo() {
      return new Promise(async (resolve, reject) => {
        getOperNoByToken({
          token: this.token
        })
          .then(async (res) => {
            console.log(res);
            console.log(typeof res);
            await this.setOperNo(res);
            console.log('res');
            
              !['', null, undefined].includes(res) ? resolve(res) : reject();
            })
            .catch(() => {
              reject()
            });
        })
    }
  },
});

export default useUserStore;
