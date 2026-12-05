<template>
  <div class="hz-login-body flex height100b">
    <div class="login-wrap">
      <div class="logo">
        <img
          v-if="isDark"
          src="@/assets/images/modules/login/login-logo-dark.png"
          alt=""
        />
        <img v-else src="@/assets/images/modules/login/login-logo.png" alt="" />
      </div>
      <p class="title">风险智能体</p>
      <div class="form-wrap">
        <p class="tit">账户密码登录</p>
        <HzForm class="hz-login-form" :model="loginForm">
          <HzFormItem class="operNo">
            <HzInput v-model="loginForm.operNo" placeholder="账户">
              <template #prefix>
                <HzIcon :color="isDark ? '#4294BD' : '#445C86'">
                  <User />
                </HzIcon>
              </template>
            </HzInput>
          </HzFormItem>
          <HzFormItem>
            <HzInput
              v-model="loginForm.password"
              placeholder="密码"
              show-password
            >
              <template #prefix>
                <HzIcon :color="isDark ? '#4294BD' : '#445C86'">
                  <Lock />
                </HzIcon>
              </template>
            </HzInput>
          </HzFormItem>
          <HzFormItem class="isRemember">
            <HzCheckbox v-model="loginForm.isRemember" label="记住密码" />
          </HzFormItem>
          <HzFormItem>
            <HzButton class="loginBtn" type="primary" @click="handleLogin">
              登 录
            </HzButton>
          </HzFormItem>
        </HzForm>
      </div>
    </div>
  </div>
</template>
<script setup>
import { reactive, onMounted } from "vue";
import { User, Lock } from "@element-plus/icons-vue";
import { useDark } from "@vueuse/core";
const isDark = useDark();
const emit = defineEmits(["onSubmit"]);

const loginForm = reactive({
  operNo: "101103",
  password: "zJ3zTCaIBBik17hhMhp/fg==",
  isRemember: false,
});

// 保存账号密码到本地存储
function saveCredentials() {
  const credentials = {
    operNo: loginForm.operNo,
    password: loginForm.password,
  };
  localStorage.setItem("savedCredentials", JSON.stringify(credentials));
}

// 清除保存的账号密码
function clearCredentials() {
  localStorage.removeItem("savedCredentials");
}

// 从本地存储加载账号密码
function loadCredentials() {
  const saved = localStorage.getItem("savedCredentials");
  if (saved) {
    try {
      const credentials = JSON.parse(saved);
      loginForm.operNo = credentials.operNo;
      loginForm.password = credentials.password;
      loginForm.isRemember = true;
    } catch (e) {
      clearCredentials();
    }
  }
}

function handleRemember() {
  if (loginForm.isRemember) {
    saveCredentials();
  } else {
    clearCredentials();
  }
}

function handleLogin() {
  emit("onSubmit", loginForm, handleRemember);
}

onMounted(() => {
  loadCredentials();
});
</script>

<style lang="scss" scoped>
.dark {
  .hz-login-body {
    --login-bg-color: #0b1d2e;
    --login-bg-boxbox-shadow: 0px 2px 14px 0px rgba(11, 29, 46, 0.65);
    --login-title-text-color: #70c7d8;
  }
  .tit {
    opacity: 0.85;
  }
}
.hz-login-body {
  align-items: center;
  justify-content: flex-end;
  --login-bg-color: #ffffff;
  --login-bg-boxbox-shadow: 0px 2px 12px 0px rgba(31, 162, 255, 0.2);
  --login-title-text-color: #1f2b44;
  .login-wrap {
    width: 608px;
    height: 720px;
    background: var(--login-bg-color);
    box-shadow: var(--login-bg-boxbox-shadow);
    border-radius: 16px;
    margin-right: 8.4%;
    .logo {
      text-align: center;
      margin-top: 120px;
      img {
        width: 165px;
        height: 46px;
      }
    }
    .title {
      text-align: center;
      margin-top: 32px;
      font-size: 30px;
      color: var(--login-title-text-color);
      font-weight: 700;
    }
    .form-wrap {
      margin-top: 40px;
      padding: 0 120px;
      .tit {
        font-size: 16px;
        color: var(--login-title-text-color);
        font-weight: 700;
      }
      .hz-login-form {
        margin-top: 16px;
        .operNo {
          margin-bottom: 24px;
        }
        .isRemember {
          margin-bottom: 24px;
          :deep(.el-checkbox) {
            height: 16px !important;
          }
        }
        .loginBtn {
          width: 100%;
          height: 40px;
          font-size: 16px;
        }
        :deep(.el-input) {
          height: 40px;
        }
      }
    }
  }
}
</style>
