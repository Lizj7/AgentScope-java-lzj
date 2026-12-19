<template>
  <index2 v-if="navMode === '2'" :is-show="isShow" :is-top-window="isTopWindow">
    <div v-show="!isShow" class="router2"></div>
  </index2>
  <index v-else :is-show="isShow" :is-top-window="isTopWindow">
    <div v-show="!isShow" class="router2"></div>
  </index>
</template>
<script setup>
import { computed, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import index from "./index.vue";
import index2 from "./index2.vue";
import useAppStore from "@/stores/base/app";
import { storeToRefs } from "pinia";

const route = useRoute();
const router = useRouter();
const appStore = useAppStore();

const { navMode, firstMenuId } = storeToRefs(appStore);

const isShow = computed(() => {
  const { name } = route;
  return !["HwzIframePage"].includes(name);
});

// 是否顶级窗口
const isTopWindow = computed(() => {
  return top.location === self.location;
});

watch(
  () => route,
  (to) => {
    if (to.name !== "WelcomeIndex" && !to.meta.hideInTagNav) {
      if (to.name === "HwzIframePage") {
        route.meta.firstMenuId = firstMenuId.value;
      } else {
        to.meta.firstMenuId !== firstMenuId.value
          ? appStore.setFirstMenuId(to.meta.firstMenuId)
          : "";
      }
    }
    if (to.name === "HwzIframePage") {
      const {
        query: { src = "", title, id },
      } = to;
      const path = src.split("?app")[0];
      appStore.setActiveTag(JSON.stringify({ title, id, path }));
    } else {
      appStore.setActiveTag(to.path);
    }
  },
  { immediate: true, deep: true },
);

watch(navMode, () => {
  appStore.setTagNavList([]);
  router.push({
    path: "/welcome/index",
  });
});
</script>
<style scoped lang="scss">
:deep(.router2) {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  background: #f5f8fc;
  position: relative;
  height: 100%;
  & > div {
    width: 100%;
    height: 100%;
    iframe {
      border: 0;
    }
  }
}
:deep(.el-main) {
  color: var(--el-text-color);
  // display: flex;
  padding: 0;
  .hz-main-content {
    width: 100%;
    // padding: 16px;
    &.noshadow {
      box-shadow: none;
    }
    overflow-x: hidden;
    & > div {
      // box-shadow: 0 1px 4px 0 rgba(31, 43, 68, 0.1);
      border-radius: 4px;
    }
    & > .hwz-full-wrap {
      margin: 0;
      padding: 0;
      background-color: transparent;
    }
  }
}
</style>
