<template>
  <div class="error-box error-box-403">
    <div class="error-text">
      <p class="error-type">
        <img src="../../assets/images/modules/error/403.png" alt="403" />
      </p>
      <p class="error-explain">抱歉，您无权访问该页面</p>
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
