<script setup>
import { ref, watch, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { mobiletype } from "@/common/utils/toolJS/mobileidentify";
import useAgentStore from "./store/agent";

let transitionName = ref("");
let keepAliveList = ref([]); //存放缓存页面的名字
const route = useRoute();

watch(
  () => route.path,
  (to, from) => {
    // 如果是null，则是前进
    if (window.history.state.forward == null) {
      //缓存
      if (route.meta.noCache) {
        keepAliveList.value.push(route.name);
      } else {
        keepAliveList.value.push("");
      }
      //路由
      if (!!route.meta.animation) {
        transitionName.value = "slide-left";
      } else {
        transitionName.value = "";
      }
    } else {
      //ios返回不需要动画
      if (mobiletype() === 1 || mobiletype() === 4) {
        transitionName.value = "slide-right";
      } else {
        transitionName.value = "no-transition";
      }
      keepAliveList.value.pop();
    }
  },
  { immediate: true, deep: true }
);

// 应用启动时加载一次智能体列表和热点话题，路由切换时各页面直接读取缓存
const agentStore = useAgentStore();
onMounted(() => {
  void agentStore.loadAgentDataOnce();
});
</script>

<template>
  <router-view v-slot="{ Component }">
    <KeepAlive>
      <component :is="Component" :key="$route.name" v-if="$route.meta.noCache" />
    </KeepAlive>
    <component :is="Component" :key="$route.name" v-if="!$route.meta.noCache" />
  </router-view>
</template>
<style>
@import "./assets/css/common.scss";
::-webkit-scrollbar {
  display: none;
}

body::-webkit-scrollbar {
  display: none;
}
html,
body {
  overscroll-behavior: none;
}
.hidden-scrollBar::-webkit-scrollbar {
  display: none;
}
.multiline-ellipsis2 {
  display: -webkit-box;
  -webkit-line-clamp: 2; /* 限制显示行数 */
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-overflow: ellipsis;
  word-break: break-all; /* 强制任意字符间断行（包括英文单词） */
  word-wrap: break-word; /* 在单词内断行（优先保留单词完整） */
  overflow-wrap: break-word; /* 现代标准，等同于 word-wrap */
}
.multiline-ellipsis_3 {
  display: -webkit-box;
  -webkit-line-clamp: 3; /* 限制显示行数 */
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-overflow: ellipsis;
  word-break: break-all; /* 强制任意字符间断行（包括英文单词） */
  word-wrap: break-word; /* 在单词内断行（优先保留单词完整） */
  overflow-wrap: break-word; /* 现代标准，等同于 word-wrap */
}
.multiline-ellipsis1 {
  display: -webkit-box;
  -webkit-line-clamp: 1; /* 限制显示行数 */
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-overflow: ellipsis;
  word-break: break-all; /* 强制任意字符间断行（包括英文单词） */
  word-wrap: break-word; /* 在单词内断行（优先保留单词完整） */
  overflow-wrap: break-word; /* 现代标准，等同于 word-wrap */
}
.del-tips {
  display: flex;
  justify-content: center;
  flex-direction: column;
  align-items: center;
  height: 200px;
  font-size: 28px;
  color: #333333;
  letter-spacing: 0;
  font-weight: 400;
}

img {
  -webkit-touch-callout: none;
}
.no-select {
  -webkit-touch-callout: none;
  user-select: none;
  -webkit-user-select: none;
  -moz-user-select: none;
}
.dashed-underline {
  -webkit-text-decoration: underline dashed #fff;
  -moz-text-decoration: underline dashed #fff;
  text-decoration: underline dashed #fff;
}
</style>
