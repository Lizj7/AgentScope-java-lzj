<template>
  <div class="error-box">
    <div class="error-text">
      <p class="error-type">
        <img src="../../assets/images/modules/error/404.png" alt="404" />
      </p>
      <p class="error-explain">抱歉，您访问的页面不存在</p>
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
