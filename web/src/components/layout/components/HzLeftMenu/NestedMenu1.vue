<template>
  <HzMenu
    class="el-menu-vertical-demo el-menu-ul"
    :default-active="activeTag"
    :collapse="true"
    @select="changePage"
    @open="handleOpen"
    @close="handleClose"
  >
    <!-- 使用递归组件处理多级菜单 -->
    <RecursiveMenu1
      v-for="item in menuData"
      :key="item.path"
      :item="item"
      :child="child"
      :is-close="isClose"
    />
  </HzMenu>
</template>
<script setup>
import { ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useRouter } from "vue-router";
import useAppStore from "@/stores/base/app";
import useUserStore from "@/stores/base/user";
import RecursiveMenu1 from "./RecursiveMenu1.vue";

const appStore = useAppStore();
const userStore = useUserStore();
const router = useRouter();

const { activeTag } = storeToRefs(appStore);
const { appName, token } = storeToRefs(userStore);

const props = defineProps({
  menuData: {
    type: Array,
    default: () => [],
    required: true,
  },
  child: {
    type: Boolean,
    default: false,
  },
  isClose: Boolean,
  backgroundColor: {
    type: String,
    default: "#545c64",
  },
  textColor: {
    type: String,
    default: "#fff",
  },
  activeTextColor: {
    type: String,
    default: "#ffd04b",
  },
});

const isCollapse = ref(props.isClose);

watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  },
);

// sub-menu展开回调
const handleOpen = () => {};

// sub-menu收起回调
const handleClose = () => {};

// 菜单激活回调
const changePage = (index) => {
  if (index.startsWith("/")) {
    router.push(index);
  } else {
    const { title, id } = JSON.parse(index);
    let { path } = JSON.parse(index);
    if (
      process.env.NODE_ENV === "development" &&
      path &&
      path.startsWith("/riskAgentWeb")
    ) {
      path = process.env.VUE_APP_HWZ_ORIGIN + path;
    }
    const src = path + (path.includes("?") ? "&" : "?") + `app=${appName.value}&&token=${token.value}`;
    router.push({
      name: "HwzIframePage",
      query: {
        title,
        id,
        src,
      },
    });
  }
};
</script>
<style lang="scss" scoped>
.el-menu-wrapper .el-menu-ul {
  scrollbar-width: none !important;
}
.el-menu-wrapper .el-menu-ul::-webkit-scrollbar {
  width: 0 !important;
}
.el-menu-wrapper {
  height: 100%;
  .el-menu-ul {
    text-align: left;
    flex: 1 1 auto;
    height: auto;
    min-height: 0;
    overflow-y: auto;
    overflow-x: hidden;
  }
  .el-menu-ul::-webkit-scrollbar {
    width: 2px;
  }
}
.el-menu {
  border-right: none !important;
  width: 100% !important;
}
</style>
