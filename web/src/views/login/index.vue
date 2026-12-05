<template>
  <div class="hz-login width100b height100b">
    <Loading v-if="loading" />
    <Login v-else :redirect="redirect" @onSubmit="submit" />
  </div>
</template>

<script setup>
import { onBeforeMount, ref } from "vue";
import Login from "./login.vue";
import Loading from "./loading.vue";
// import Apis from "apis";
import useAppStore from "stores/base/app";
import useUserStore from "stores/base/user";
import { getCurrentInstance } from "vue";
import { useRouter, useRoute } from "vue-router";
import { loginApi } from '@/apis/common';
// 获取app.config.globalProperties上定义的属性
const { proxy } = getCurrentInstance();

// const { loginApi } = Apis;
const { push } = useRouter();
const route = useRoute();

const loading = ref(false);
const AppStore = useAppStore();
const UserStore = useUserStore();

function submit(loginForm, func) {
  const params = {
    operNo: loginForm.operNo,
    password: "O7BicLrQ5tO9Nkjgc0kHtQ==",
    loginType: "",
    channel: "PC",
    serviceUrlString: "",
    macAddr: "005056a52cc9|",
    service: "http://158.1.3.213:8080/#/login",
    verifyCode: "",
  };
  AppStore.setTagNavList([]);
  loginApi(params).then((res) => {
    func();
    console.log(res);
    let { loginResult } = res;
    loading.value = true;
    UserStore.setToken(loginResult.tokenInfo);

    UserStore.getUserInfo()
      .then(async () => {
        await AppStore.getMenusList();
        // await AppStore.getBtnsLimit();
        await UserStore.getAppName();
        // await AppStore.getOutPath();
        console.log(proxy.$rootNodeNo, proxy.$rootNormalNodeName);
        push("/agentTask");
      })
      .catch(() => {
        loading.value = false;
      });
    });
}

const redirect = ref(false);
const reLogin = (flag) => {
  UserStore.setToken('');
  const loginUrl = import.meta.env.VITE_APP_LOGIN_HWZ;
  if (!loginUrl) {
    window.location.href = '/riskAgentWeb/login';
    return;
  }
  window.location.href = loginUrl;
};
const initPage = () => {
  const token = route.query.token;
  const redirectPath = route.query.redirectPath;
  const bool = import.meta.env.MODE === 'production'
  redirect.value = Boolean(token || bool);
  if (token && true) {
    push('/login');
    loading.value = true;
    if (token !== UserStore.token) {
      AppStore.setTagNavList([]);
      UserStore.setToken(token);
      console.log(token)
      UserStore.getOperNo()
        .then(async () => {
          await UserStore.getUserInfo();
          await AppStore.getMenusList();
          // await AppStore.getBtnsLimit();
          await UserStore.getAppName();
          // await AppStore.getOutPath();
          // console.log(proxy.$rootNodeNo, proxy.$rootNormalNodeName);
          push(redirectPath || "/agentTask");
        })
        .catch(() => {
          // loading.value = false;
          reLogin(true);
        });
    } else {
      push(redirectPath || '/agentTask');
    }
  } else if (bool) {
    // loading.value = false;
    // reLogin(true); //无 token 算用户退出登录
    if (route.path !== '/login' && route.path !== '/') {
       reLogin(true);
    } else {

    }
  }
};
initPage();
</script>
<style lang="scss" scoped>
.dark .hz-login {
  --login-bg-image-url: url("@/assets/images/modules/login/loginbg-dark.jpg")
    no-repeat center;
}
.hz-login {
  --login-bg-image-url: url("@/assets/images/modules/login/loginbg.jpg")
    no-repeat center;
  background: var(--login-bg-image-url);
  background-size: 100% 100%;
  min-height: 924px;
}
</style>
