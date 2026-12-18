<template>
  <div class="hz-loading-body height100b flex">
    <div class="loading-wrap">
      <div class="logo">
        <img
          v-if="isDark"
          src="@/assets/images/modules/login/login-logo-dark.png"
          alt=""
        />
        <img v-else src="@/assets/images/modules/login/login-logo.png" alt="" />
      </div>
      <div class="title">风险智能体</div>
      <div class="loading-img">
        <img
          class="loading1 height100b"
          src="@/assets/images/modules/login/loading1.png"
          alt=""
        />
        <img
          v-if="isDark"
          class="loading2 width100b"
          src="@/assets/images/modules/login/loading2-dark.png"
          alt=""
        />
        <img
          v-else
          class="loading2 width100b"
          src="@/assets/images/modules/login/loading2.png"
          alt=""
        />
      </div>
      <div class="tit">全力加载中，请稍后…</div>
    </div>
  </div>
</template>
<script setup>
import { useDark } from "@vueuse/core";
const isDark = useDark();
</script>
<style lang="scss" scoped>
@keyframes rotate {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

.dark .hz-loading-body {
  --login-loading-bg-color: #0b1d2e;
  --login-loading-bg-boxbox-shadow: 0px 2px 14px 0px rgba(11, 29, 46, 0.65);
  --login-loading-title-text-color: #70c7d8;
  --login-loading-tit-text-color: #29aac9;
  .tit {
    opacity: 0.9;
  }
}
.hz-loading-body {
  --login-loading-bg-color: #ffffff;
  --login-loading-bg-boxbox-shadow: 0px 2px 12px 0px rgba(31, 162, 255, 0.2);
  --login-loading-title-text-color: #1f2b44;
  --login-loading-tit-text-color: #445c86;
  justify-content: center;
  align-items: center;
  .loading-wrap {
    width: 87.5%;
    height: 784px;
    background: var(--login-loading-bg-color);
    box-shadow: var(--login-loading-bg-boxbox-shadow);
    border-radius: 16px;
    text-align: center;
    .logo {
      padding-top: 80px;
      img {
        width: 165px;
        height: 46px;
      }
    }
    .title {
      font-size: 30px;
      color: var(--login-loading-title-text-color);
      font-weight: 700;
      margin-top: 32px;
    }
    .loading-img {
      position: relative;
      height: 368px;
      width: 560px;
      margin: 0 auto;
      margin-top: 40px;
      .loading1 {
        position: absolute;
        left: 99px;
        top: 0;
        width: 362px;
        z-index: 1;
        animation: rotate 4s linear infinite;
      }
      .loading2 {
        position: absolute;
        left: 0;
        top: 40px;
      }
    }
    .tit {
      font-size: 20px;
      color: var(--login-loading-tit-text-color);
      font-weight: 400;
      margin-top: 66px;
    }
  }
}
</style>
