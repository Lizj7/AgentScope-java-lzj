<template>
  <div class="el-menu el-menu-wrapper" :class="{ 'has-chat-sidebar': hasChatSidebar }">
    <div v-if="navMode === '2'" class="marginBottom16">
      <img src="../../../../assets/images/modules/menu/logo.svg" />
      <span v-if="!isCollapse" style="color: #689bff; margin-left: 8px"
        >风险智能体</span
      >
    </div>
    <template v-if="menuShowType == '0'">
      <NestedMenu :menu-data="menuList" :is-close="isClose" />
    </template>
    <template v-else-if="menuShowType == '1'">
      <NestedMenu1 :menu-data="menuList" :is-close="isClose" />
    </template>
    <slot></slot>
  </div>
</template>
<script setup>
import { ref, watch, onBeforeMount, computed } from "vue";
import { storeToRefs } from "pinia";
import useAppStore from "@/stores/base/app";
import NestedMenu from "./NestedMenu.vue";
import NestedMenu1 from "./NestedMenu1.vue";

const appStore = useAppStore();
const { navMode, menuShowType, menus } = storeToRefs(appStore);

const props = defineProps({
  isClose: Boolean,
  childrenMenus: Array,
  hasChatSidebar: {
    type: Boolean,
    default: false,
  },
});

const navList = computed(() => {
  return menus.value || [];
});

const menuList = ref([]);
watch(
  () => props.childrenMenus,
  (val) => {
    menuList.value = val;
  },
);

const isCollapse = ref(props.isClose);
watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  },
);

onBeforeMount(() => {
  menuList.value = props.childrenMenus ? props.childrenMenus : navList.value;
});
</script>
<style lang="scss" scoped>
// 颜色变量
$background-menu-color: transparent; // 菜单默认背景色
$shadow-menu-color: rgba(0, 0, 0, 0.1); // 弹出菜单阴影色
$active-font-menu-color: #3992bc; // 菜单激活字体色
$popper-menu-color: #ffffff; // 左侧栏收齐时二级菜单背景色

// 文字高亮
@mixin text-highlight {
  color: $active-font-menu-color !important;
  i {
    color: $active-font-menu-color;
  }
}

// 单项菜单样式
@mixin menu-item {
  background: $background-menu-color !important;
  height: 40px;
  line-height: 40px;
  flex: 0 0 40px;
  color: $active-font-menu-color;
}

.hz-header-logo {
  width: 200px;
  height: 45px;
  display: inline;
  font-weight: bold;
  // margin: 12px 12px 0 0;
  margin: 10px 0 0 -26px;
  // background-color: #689BFF;
}
.marginBottom16 {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  //justify-content: center;
  margin-bottom: 0;
  height: 48px !important;
  overflow: hidden;
  width: 200px;
  padding-left: 8px;
  img {
    width: 32px;
    height: 32px;
  }
  span {
    // font-size: 16px;
    // font-weight: bold;
    // color: #fff;
    font-family: SourceHanSansCN-Medium;
    font-size: 16px;
    color: #3992bc !important;
    text-align: left;
    line-height: 24px;
    font-weight: bold;
  }
}
.el-menu-wrapper {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;

  :deep(.el-menu-ul) {
    text-align: left;
    overflow-y: auto;
    overflow-x: hidden;
    flex: 1 1 0;
    height: auto;
    min-height: 0;
  }

  &.has-chat-sidebar {
    :deep(.el-menu-ul) {
      flex: 0 1 auto;
      height: auto;
      max-height: 42%;
      border-bottom: 1px solid #edf2f8;
      padding-bottom: 6px;
    }
  }

  .el-menu-ul::-webkit-scrollbar {
    width: 2px;
  }
  & > i {
    height: 40px;
    display: block;
    line-height: 40px;
    // background: white;
  }
}
.search {
  line-height: 32px;
  padding: 0 8px;
  height: 48px;
  .search-info {
    padding: 4px 8px 4px 8px;
    display: flex;
    background: #f9fbfd;
    border-radius: 6px;
    height: 42px;
    img {
      cursor: pointer;
      //   margin-right: 8px;
    }
  }
}
.el-tooltip {
  padding-left: 12px !important;
}
.el-menu-item.is-active {
  background-color: #f4fbff !important;
  color: #3992bc !important;
  border-right: 4px solid #3992bc;
}
.search-info .el-select .el-input__inner {
  border: none !important;
  background: transparent !important;
}
</style>
