<template>
  <div class="hz-header">
    <div class="header-title">
      <img src="../../../../assets/images/modules/menu/logo.svg" />
      <h3>标准化框架</h3>
    </div>
    <ul class="hz-header-right-content">
      <li class="message-icon">
        <img
          v-if="isDark"
          src="../../../../assets/images/modules/menu/message-dark.svg"
        />
        <img
          v-else
          src="../../../../assets/images/modules/menu/message-light.svg"
        />
      </li>
      <li class="message-icon" @click="themeDialog = true">
        <img
          v-if="isDark"
          src="../../../../assets/images/modules/menu/setting-dark.svg"
        />
        <img
          v-else
          src="../../../../assets/images/modules/menu/setting-light.svg"
        />
      </li>
      <li>
        <HzPopover width="auto" placement="bottom" trigger="hover">
          <div class="user-info">
            <div class="user-info-item">
              <span class="label">操作员：</span>
              <span class="value">{{
                userInfo.operName + "（" + userInfo.operNo + "）" || "用户"
              }}</span>
            </div>
            <div class="user-info-item">
              <span class="label">机构：</span>
              <span class="value">{{ userInfo.nodeName || "杭州银行" }}</span>
            </div>
            <div class="user-info-item" style="margin-bottom: 8px">
              <span class="label">系统时间：</span>
              <span class="value">{{ userInfo.rowDate || "空" }}</span>
            </div>
            <div class="identity-item" @click="handleCommand('changeTheme')">
              <img
                v-if="isDark"
                src="../../../../assets/images/modules/menu/setting-dark.svg"
              />
              <img
                v-if="!isDark"
                src="../../../../assets/images/modules/menu/setting-light.svg"
              />
              <span style="margin-left: 8px">外观设置</span>
            </div>
            <div class="identity-item" @click="handleCommand('out')">
              <img
                v-if="isDark"
                src="../../../../assets/images/modules/menu/log-out-dark.svg"
              />
              <img
                v-if="!isDark"
                src="../../../../assets/images/modules/menu/log-out-light.svg"
              />
              <span style="margin-left: 8px">退出登录</span>
            </div>
          </div>
          <template #reference>
            <div class="header-right-tit">
              <img
                style="
                  width: 32px;
                  margin-right: 6px;
                  border-radius: 50%;
                  object-fit: cover;
                "
                src="../../../../assets/images/modules/menu/smart-child.svg"
              />
              <span id="user-span" class="user-span">{{
                userInfo.operName || "用户"
              }}</span>
              <hz-icon><CaretBottom /></hz-icon>
            </div>
          </template>
        </HzPopover>
      </li>
    </ul>
    <!--hz-header-right-content-->
    <div ref="topMenuWarp" class="topMenuWarp">
      <!--有children start-->
      <div
        v-for="(v, i) in navList"
        :key="i"
        ref="topMenu"
        class="topMenu"
        :style="{ display: v.hideInTagNav !== '1' ? 'block' : 'none' }"
      >
        <HzPopover
          v-if="v.children && v.children.length && v.isLeaf !== '1'"
          placement="bottom"
          trigger="hover"
          :show-after="ocdelay"
          :hide-after="ocdelay"
          popper-class="topMenuPop"
          @show="handleShow(i)"
        >
          <template #reference>
            <div
              ref="topMenuItem"
              class="topMenuItem"
              :class="{ active: v.id === route.meta.firstMenuId }"
              @click="changeActive(i)"
            >
              <hz-icon class="topMenuIcon">
                <component :is="getNewIconName(v.icon)" />
              </hz-icon>
              <div class="topMenuText">{{ v.name }}</div>
            </div>
          </template>
          <item1 :menus="v.children" @open-page="openPage"></item1>
        </HzPopover>
        <!--有children end-->
        <!--无children start-->
        <div
          v-else
          ref="topMenuItem"
          class="topMenuItem"
          :class="{ active: v.id === route.meta.firstMenuId }"
          @click="openPage(v)"
        >
          <hz-icon class="topMenuIcon">
            <component :is="getNewIconName(v.icon)" />
          </hz-icon>
          <div class="topMenuText">{{ v.name }}</div>
        </div>
        <!--无children end-->
      </div>
      <item2
        v-show="hidePoint"
        :menus="hideMenus"
        @open-page="openPage"
      ></item2>
    </div>
    <HzDialog v-model="themeDialog" :draggable="true" title="外观设置">
      <div class="theme-list">
        <ul class="theme-ul">
          <li :class="{ 'is-active': theme === 'light' }">
            <img src="" width="176" height="176" />
          </li>
          <li :class="{ 'is-active': theme === 'dark' }">
            <img src="" width="176" height="176" />
          </li>
          <li :class="{ 'is-active': theme === 'auto' }">
            <img src="" width="176" height="176" />
          </li>
        </ul>
        <hz-radio-group v-model="theme">
          <hz-radio label="light">浅色</hz-radio>
          <hz-radio label="dark">深色</hz-radio>
          <hz-radio label="auto">自动</hz-radio>
        </hz-radio-group>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <HzButton type="primary" @click="handleThemeChange(theme)"
            >应用</HzButton
          >
          <HzButton @click="themeDialog = false">取消</HzButton>
        </span>
      </template>
    </HzDialog>
  </div>
  <!--hz-header-->
</template>
<script setup>
import { ref, computed, onMounted } from "vue";
import useAppStore from "@/stores/base/app.js";
import useUserStore from "@/stores/base/user.js";
import { storeToRefs } from "pinia";
import item1 from "./MenuItem1.vue";
import item2 from "./MenuItem2.vue";
import { useRouter, useRoute } from "vue-router";
import { getNewIconName } from "@/utils/iconNameMap.js";
import { useDark, useToggle } from "@vueuse/core";

const isDark = useDark();
const appStore = useAppStore();
const userStore = useUserStore();
const router = useRouter();
const route = useRoute();

const { userInfo, appName, token } = storeToRefs(userStore);
const { menus, themeMode } = storeToRefs(appStore);

const topMenuWarp = ref(null);
const topMenu = ref(null);
const topMenuItem = ref(null);

const showNum = ref(10);
const ocdelay = ref(0);
const hidePoint = ref(false);

const framesName = [
  "MenuManage",
  "RoleManage",
  "UserManage",
  "ParamsManage",
  "PublicDictionaries",
  "Mail"
];

const navList = computed(() => {
  // 显示的菜单
  return menus.value.slice(0, showNum.value) || [];
});
const hideMenus = computed(() => {
  // 被隐藏的菜单
  return menus.value.slice(showNum.value, menus.value.length) || [];
});

const themeDialog = ref(false);
const theme = ref(themeMode.value);
const handleThemeChange = (val) => {
  // 切换颜色的逻辑
  switch (val) {
    case "light":
      useToggle(isDark)(false);
      appStore.setTheme("light");
      themeDialog.value = false;
      break;
    case "dark":
      useToggle(isDark)(true);
      appStore.setTheme("dark");
      themeDialog.value = false;
      break;
    case "auto":
      {
        // 根据当前时间切换外观
        const hour = new Date().getHours();
        useToggle(isDark)(hour < 8 || hour > 18);
        appStore.setTheme("auto");
        themeDialog.value = false;
      }
      break;
    default:
      break;
  }
};

const handleCommand = (command) => {
  // 用户名下拉选项点击事件
  if (command === "out") {
    // 点击退出登录
    userStore.setToken("");
    router.push({ path: "/login" });
  }
  if (command === "changeTheme") {
    // 点击打开切换外观弹窗
    themeDialog.value = true;
  }
};

const changeActive = () => {};

/**二级菜单显示时触发
 * @param { Number } i 主菜单的下标
 */
const handleShow = () => {};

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
const openPage = (obj) => {
  const index = setIndex(obj, framesName);
  if (index.startsWith("/") && !index.startsWith("/riskAgentWeb")) {
    router.push(index);
  } else {
    const { title, id } = JSON.parse(index);
    let { path } = JSON.parse(index);
    if (
      import.meta.env.NODE_ENV === "development" &&
      path.startsWith("/riskAgentWeb")
    ) {
      path = import.meta.env.VUE_APP_HWZ_ORIGIN + path;
    }
    const src = path + `?app=${appName.value}&&token=${token.value}`;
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

//判断是否触发多余菜单隐藏
const toggleMenus = () => {
  const topMenuWarpWidth = topMenuWarp.value.clientWidth;
  const topMenuWidth = topMenu.value[0].offsetWidth;
  showNum.value = Math.floor(topMenuWarpWidth / topMenuWidth);
  console.log("一级菜单总数量", menus.value.length);
  if (showNum.value < menus.value.length) {
    hidePoint.value = true;
  } else {
    hidePoint.value = false;
  }
  console.log("最大显示：", showNum.value);
  console.log("被隐藏的菜单：", hideMenus.value);
};

const fd = (fn, delay) => {
  let timer = null;
  return function () {
    clearTimeout(timer);
    timer = setTimeout(() => {
      fn();
      timer = null;
    }, delay);
  };
};

onMounted(() => {
  toggleMenus();
  window.onresize = fd(toggleMenus, 500);
});
</script>
<style
  lang="scss"
  src="../../../../styles/styleLayout/HzHeaderMenuBase.scss"
></style>

<style
  scoped
  lang="scss"
  src="../../../../styles/styleLayout/HzHeaderMenu.scss"
></style>
<style lang="scss" scoped>
$primary-theme-color: #3992bc, #f39c12, #2f9688, #287eff;
$font-theme-color: #3992bc, #f39c12, #2f9688, #287eff;
$theme-arr: default, yellow, green, lightblue;
$i: 1;
@mixin color($color, $name) {
  @each $theme in $theme-arr {
    $themeSelector: "[data-theme=" + #{$theme} + "]";
    #{$themeSelector} & {
      #{$name}: nth($color, $i);
    }
    $i: $i + 1;
  }
}

// 菜单弹窗
.theme-list {
  .theme-ul {
    display: flex;
    justify-content: center;
    margin-bottom: 13px;
    li {
      margin: 0 12px;
      height: 176px;
      border: 1px solid transparent;
    }
  }
  :deep(.el-radio-group) {
    display: flex;
    justify-content: center;
    .el-radio {
      width: 176px;
      text-align: center;
    }
  }
}

// 用户弹窗
.user-info {
  width: 200px;
  margin-bottom: -10px;
  .user-info-item {
    padding: 4px 0;
    .label {
      color: var(--user-popover-label-text-color);
    }
    .value {
      color: var(--user-popover-value-text-color);
    }
  }
  .identity-item {
    padding: 10px 0;
    display: flex;
    justify-content: center;
    align-items: center;
    border-top: var(--user-popover-box-shadow);
    color: var(--user-popover-value-text-color);
    cursor: pointer;
  }
}
</style>
