<template>
  <div class="error-box error-box-500">
    <div class="error-text">
      <p class="error-type">
        <img src="../../assets/images/modules/error/500.png" alt="500" />
      </p>
      <p class="error-explain">抱歉，服务器出错了</p>
      <HzButton type="primary" @click="backHome">返回首页</HzButton>
    </div>
  </div>
</template>

<script setup>
import { bus } from "@/utils/eventBus";
import { useRoute } from "vue-router";
const route = useRoute();
const backHome = () => {
  /**
   * closePage事件方法
   * 第二个参数是要关闭的页面
   * 第三个是要打开的页面
   */
  bus.emit("closePage", {
    page: route,
    to: { path: "/welcome/index" },
  });
};
</script>

<style scoped lang="scss" src="@/styles/error/index.scss"></style>
