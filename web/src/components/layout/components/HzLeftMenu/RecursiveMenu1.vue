<template>
  <HzSubMenu
    v-if="
      (item.children &&
        item.children.length > 0 &&
        item.isLeaf !== '1' &&
        child &&
        !item.hideInTagNav) ||
      (item.children &&
        item.children.length > 0 &&
        item.isLeaf !== '1' &&
        !child)
    "
    :key="item.id"
    popper-class="menu-popper"
    :class="{
      'submenu-title': isCollapse && findItemByIndex(item.children, activeTag),
      submenuPadding: true,
    }"
    :index="String(item.id)"
  >
    <template #title>
      <hz-icon
        v-if="!child"
        :style="
          findItemByIndex(item.children, activeTag) ? 'color:#3992BC' : ''
        "
      >
        <component :is="getNewIconName(item.icon)" />
      </hz-icon>
      <span
        :style="child ? 'margin-left: 20px;' : ''"
        :class="{
          'submenu-title_active': findItemByIndex(item.children, activeTag),
          'default-span': true,
        }"
        :title="item.name"
        >{{ item.name }}</span
      >
    </template>
    <recursive-menu
      v-for="itemChild in item.children"
      :key="itemChild.id"
      :item="itemChild"
      :child="true"
    />
  </HzSubMenu>
  <template v-else>
    <HzMenuItem
      v-if="(child && item.hideInTagNav === '0') || !child"
      :key="item.id"
      class="child-text"
      :class="{ 'child-li': child }"
      :index="setIndex(item, framesName)"
    >
      <template #default>
        <hz-icon v-if="!child">
          <component :is="getNewIconName(item.icon)" />
        </hz-icon>
        <span
          :title="item.name"
          :class="isCollapse ? 'newLeft' : 'default-span'"
          >{{ item.name }}</span
        >
      </template>
    </HzMenuItem>
  </template>
</template>
<script setup>
import { ref, watch } from "vue";
import { useRouter } from "vue-router";
import { storeToRefs } from "pinia";
import useAppStore from "@/stores/base/app";
import useUserStore from "@/stores/base/user";
import { getNewIconName } from "@/utils/iconNameMap";

const appStore = useAppStore();
const userStore = useUserStore();
const router = useRouter();

const { activeTag } = storeToRefs(appStore);

const props = defineProps({
  item: {
    type: Object,
    required: true,
  },
  child: {
    type: Boolean,
    default: false,
  },
  isClose: Boolean,
});

const isCollapse = ref(props.isClose);
const framesName = [
  "MenuManage",
  "RoleManage",
  "UserManage",
  "ParamsManage",
  "PublicDictionaries",
  "Mail"
];

watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  },
);

const findItemByIndex = (arr, targetNavTag) => {
  if (!arr || !Array.isArray(arr) || typeof targetNavTag !== "string") {
    return null;
  }
  for (const item of arr) {
    if (item.path === targetNavTag) {
      return true;
    }
    if (item.children && Array.isArray(item.children)) {
      const result = findItemByIndex(item.children, targetNavTag);
      if (result) {
        return result;
      }
    }
  }
  return null;
};

// 过滤：本地路由（path 以 / 开头且非完整 HTTP URL）直接返回 path，外链页面包装为 JSON
const setIndex = (menu, framesNameInfo) => {
  if (framesNameInfo.includes(menu.routerName)) {
    const { path, name, routerName } = menu;
    return JSON.stringify({
      title: name,
      id: routerName,
      path,
    });
  }
  // 完整 HTTP URL 外链也包装为 JSON，避免 changePage 中 JSON.parse 报错
  if (menu.path && menu.path.startsWith('http')) {
    return JSON.stringify({
      title: menu.name,
      id: menu.routerName || String(menu.id),
      path: menu.path,
    });
  }
  return menu.path;
};
</script>
<style lang="scss" scoped>
.default-span {
  margin-left: 8px !important;
  width: auto !important;
  height: auto !important;
  line-height: 22px !important;
  white-space: nowrap !important;
  visibility: visible !important;
  animation-fill-mode: forwards;
}
</style>
