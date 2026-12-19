<template>
  <div class="menu-box el-menu el-menu-wrapper" :class="{ 'has-chat-sidebar': hasChatSidebar }">
    <div class="marginBottom16">
      <img src="../../../../assets/images/modules/menu/logo.svg" />
      <span v-if="!isCollapse" style="color: #689bff; margin-left: 8px"
        >风险智能体</span
      >
    </div>
    <HzMenu
      ref="menu"
      class="el-menu-vertical-demo el-menu-ul"
      :default-active="activeTag"
      :text-color="'#6B8CAE'"
      background-color="#1F2B44"
      :collapse="isCollapse"
      @select="changePage"
      @open="handleOpen"
      @close="handleClose"
    >
      <template v-for="item in menuList">
        <template v-if="item.hideInTagNav === '0'">
          <HzPopover
            v-if="
              item.children && item.children.length > 0 && item.isLeaf !== '1'
            "
            :key="item.id"
            width="auto"
            placement="right-start"
            :show-arrow="false"
            :offset="4"
          >
            <template #reference>
              <HzSubMenu
                ref="submenu1"
                :class="{ 'menu-per': isCollapse }"
                popper-class="menu-popper"
                :index="String(item.id)"
              >
                <template #title>
                  <div
                    class="submenu-title"
                    :class="{
                      'submenu-title_active': findItemByIndex(
                        item.children,
                        activeTag,
                      ),
                    }"
                  >
                    <hz-icon :class="item.icon ? 'icon-default' : ''">
                      <component
                        :is="getNewIconName(item.icon)"
                        v-if="item.icon"
                        :color="
                          findItemByIndex(item.children, activeTag)
                            ? 'var(--top-menu-active-text-color)'
                            : ''
                        "
                      />
                    </hz-icon>
                    <span
                      :class="isCollapse ? 'newLeft' : ' default-span'"
                      :title="item.name"
                      >{{ item.name }}
                    </span>
                  </div>
                </template>
              </HzSubMenu>
            </template>
            <div class="submenu-box" style="max-height: 80vh; overflow-y: auto">
              <div v-for="item1 in item.children" :key="item1.id">
                <template v-if="item1.hideInTagNav === '0'">
                  <div
                    :key="item1.id"
                    :class="{
                      'is-active': isChecked(item1),
                    }"
                    :index="String(item1.id)"
                    class="second-title"
                    @click="
                      !(
                        item1.children &&
                        item1.children.length > 0 &&
                        item1.isLeaf !== '1'
                      ) && jumpRoute(item1)
                    "
                  >
                    <span class="left-line"></span>
                    {{ item1.label }}
                  </div>
                  <div class="second-menu">
                    <div
                      v-for="item2 in item1.children"
                      :key="item2.id"
                      class="menu-item ellipsis"
                    >
                      <span
                        v-if="item2.hideInTagNav === '0'"
                        :class="{
                          'is-active': isChecked(item2),
                        }"
                        class="ellipsis"
                        :title="item2.label"
                        @click="jumpRoute(item2)"
                        >{{ item2.label }}</span
                      >
                    </div>
                  </div>
                </template>
              </div>
            </div>
          </HzPopover>
          <HzMenuItem
            v-else
            :key="item.id"
            :index="setIndex(item, framesName)"
            class="child-text"
          >
            <hz-icon :class="item.icon ? 'icon-default' : ''">
              <component :is="getNewIconName(item.icon)" v-if="item.icon" />
            </hz-icon>
            <span
              :title="item.name"
              :class="isCollapse ? 'newLeft' : 'default-span'"
              >{{ item.name }}</span
            >
          </HzMenuItem>
        </template>
      </template>
    </HzMenu>
    <slot></slot>
  </div>
</template>
<script setup>
import { onBeforeMount, ref, watch, computed } from "vue";
import { useRouter } from "vue-router";
import { storeToRefs } from "pinia";
import useAppStore from "@/stores/base/app";
import useUserStore from "@/stores/base/user";
import { getNewIconName } from "@/utils/iconNameMap.js";

const router = useRouter();
const appStore = useAppStore();
const userStore = useUserStore();

const { menus, activeTag } = storeToRefs(appStore);
const { appName, token } = storeToRefs(userStore);

const props = defineProps({
  isClose: {
    type: Boolean,
    default: true,
  },
  childrenMenus: Array,
  hasChatSidebar: {
    type: Boolean,
    default: false,
  },
});

const isCollapse = ref(props.isClose);
const menuList = ref([]);
const framesName = [
  "MenuManage",
  "RoleManage",
  "UserManage",
  "ParamsManage",
  "PublicDictionaries",
  "Mail"
];

const navList = computed(() => {
  return menus.value || [];
});

const isChecked = (item) => {
  let childSelect = false;
  if (item.children?.length) {
    item.children.forEach((items) => {
      if (items.path === activeTag.value) {
        childSelect = true;
        return;
      }
    });
  }
  if (item.path === activeTag.value || childSelect) {
    return true;
  }
  return false;
};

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

// 过滤：本地路由直接返回 path，外链页面（含 framesName 和完整 HTTP URL）包装为 JSON
const setIndex = (menu, framesNameInfo) => {
  if (framesNameInfo.includes(menu.routerName)) {
    const { path, name, routerName } = menu;
    return JSON.stringify({
      title: name,
      id: routerName,
      path,
    });
  }
  // 完整 HTTP URL 外链也包装为 JSON，保持与菜单点击逻辑一致
  if (menu.path && menu.path.startsWith('http')) {
    return JSON.stringify({
      title: menu.name,
      id: menu.routerName || String(menu.id),
      path: menu.path,
    });
  }
  return menu.path;
};

const jumpRoute = (item) => {
  const index = setIndex(item, framesName);
  if (index.startsWith("/riskAgentWeb")) {
    //对应layout $route
    let { name, id, path } = item;
    if (
      import.meta.env.MODE === "development" &&
      path.startsWith("/riskAgentWeb")
    ) {
      path = import.meta.env.VITE_APP_HWZ_ORIGIN + path;
    }
    const src = path + `?app=${appName.value}&&token=${token.value}`;
    router.push({
      name: "HwzIframePage",
      query: {
        title: name,
        id,
        src,
      },
    });
  } else if (index.startsWith("/")) {
    // 本地路由
    router.push(index);
  } else {
    // 外链页面（JSON 格式或完整 HTTP URL）
    let title, id, path;
    if (index.startsWith("{")) {
      ({ title, id, path } = JSON.parse(index));
    } else {
      title = item.name;
      id = item.routerName || String(item.id);
      path = index;
    }
    if (
      import.meta.env.MODE === "development" &&
      path &&
      path.startsWith("/riskAgentWeb")
    ) {
      path = import.meta.env.VITE_APP_HWZ_ORIGIN + path;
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

watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  },
);
watch(
  () => props.childrenMenus,
  (val) => {
    menuList.value = val;
  },
);

onBeforeMount(() => {
  menuList.value = props.childrenMenus ? props.childrenMenus : navList.value;
});
</script>
<style lang="scss" scoped>
.el-menu-wrapper .el-menu-ul {
  scrollbar-width: none !important;
}
.el-menu-wrapper .el-menu-ul::-webkit-scrollbar {
  width: 0 !important;
}
:deep(.el-sub-menu__icon-arrow) {
  display: none;
}
// 顶部标题样式
.marginBottom16 {
  display: flex;
  align-items: center;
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
    font-family: SourceHanSansCN-Medium;
    font-size: 16px;
    color: #3992bc !important;
    text-align: left;
    line-height: 24px;
    font-weight: bold;
  }
}

// 本组件根元素
.menu-box {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  .el-menu-ul {
    flex: 1;
    min-height: 0;
    overflow-y: auto;
    background-color: transparent !important; // 菜单背景色
    :deep(.el-sub-menu__title),
    :deep(.el-menu-item) {
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      background-color: transparent !important;
    }
  }
  &.has-chat-sidebar {
    .el-menu-ul {
      flex: 0 1 auto;
      max-height: 42%;
      border-bottom: 1px solid #edf2f8;
      padding-bottom: 6px;
    }
  }
}

.ellipsis {
  overflow: hidden;
  word-wrap: normal;
  white-space: nowrap;
  text-overflow: ellipsis;
}

// 展开菜单全称
.default-span {
  margin-left: 8px !important;
  width: auto !important;
  height: auto !important;
  white-space: nowrap !important;
  visibility: visible !important;
  animation-fill-mode: forwards;
}
// 收起菜单全称，只显示图标
.newLeft {
  height: 0;
  width: 0;
  white-space: nowrap;
  overflow: hidden;
  display: inline-block;
}

// 二级菜单的标题
.second-title {
  height: 16px;
  display: flex;
  align-items: center;
  margin-top: 16px;
  font-family: SourceHanSansCN-Bold;
  font-size: 14px;
  color: var(--header-text-color);
  white-space: nowrap;
  //   line-height: 22px;
  font-weight: 700;
  cursor: pointer;
  .left-line {
    margin: 0 8px 0 16px;
    width: 4px;
    height: 16px;
    display: inline-block;
    background: var(--el-color-primary);
    background-image: linear-gradient(174deg, #0093e8 0%, #80d0c7 100%);
  }
  &.is-active {
    color: var(--top-menu-active-text-color);
  }
}
.second-title:hover {
  color: var(--el-color-primary);
}
// 二级菜单的样式
.second-menu {
  margin: 8px 8px 8px 16px;
  border-top: 1px solid #e6effa;
  max-width: 532px;
  max-height: 80vh;
  overflow-y: auto;
  padding: 8px 12px;
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-start;
  .menu-item {
    cursor: pointer;
    width: 112px;
    height: 22px;
    margin-bottom: 8px;
    font-family: SourceHanSansCN-Regular;
    font-size: 14px;
    color: var(--top-menu-text-color);
    text-align: left;
    line-height: 22px;
    font-weight: 400;
    // margin-right: 24px;

    .is-active {
      color: var(--top-menu-active-text-color);
    }
  }
  .menu-item:hover {
    color: var(--el-color-primary);
  }
  .menu-item:not(:last-child):not(:nth-child(4n)) {
    margin-right: 20px; /* 设置除行尾元素以外的元素的右边距 */
  }
}
.submenu-title {
  &_active {
    color: var(--top-menu-active-text-color);
  }
}
</style>
