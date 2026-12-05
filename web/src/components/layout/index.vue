<template>
  <HzContainer direction="vertical" style="height: 100%">
    <HzHeader v-if="fullscreen !== 'y'" height="64px">
      <HzHeaderMenu>Header</HzHeaderMenu>
    </HzHeader>
    <HzContainer style="height: calc(100% - 64px)">
      <HzContainer direction="vertical">
        <HzHeader height="40px">
          <HzNavTab></HzNavTab>
        </HzHeader>
        <HzMain id="HZMain">
          <div
            v-show="isShow"
            class="hz-main-content"
            :class="{ noshadow: noshadow }"
          >
            <keep-alive :include="cacheList" :exclude="exclude">
              <router-view />
            </keep-alive>
          </div>
          <slot></slot>
        </HzMain>
      </HzContainer>
    </HzContainer>
  </HzContainer>
</template>
<script setup>
import { onMounted } from "vue";
import { storeToRefs } from "pinia";
import { useRoute } from "vue-router";
import useAppStore from "@/stores/base/app";
import HzHeaderMenu from "./components/HzHeaderMenu/HzHeaderMenu.vue";
import HzNavTab from "./components/HzNavTab.vue";
defineOptions({
  name: "HzLayout",
});

const appStore = useAppStore();
const route = useRoute();

const { fullscreen, noshadow, exclude, cacheList } = storeToRefs(appStore);

defineProps({
  isShow: Boolean,
  isTopWindow: {
    type: Boolean,
    default: true,
  },
});

onMounted(() => {
  if (route.query.fullScreen === "y") {
    appStore.setFullscreen("y");
  } else {
    appStore.setFullscreen("n");
  }
});
</script>
<style scoped lang="scss" src="../../styles/styleLayout/index.scss"></style>
