<template>
  <HzContainer direction="vertical" style="height: 100%">
    <HzContainer style="height: 100%">
      <HzAside
        v-show="openQuick"
        v-if="isTopWindow && fullscreen !== 'y'"
        :class="isClose ? 'lack_nav' : ''"
        width="200px"
      >
        <HzLeftMenu1
          v-if="menuShowType == '2'"
          :is-close="isClose"
          :has-chat-sidebar="isAgentTaskPage"
          @expand-menu="closeMenu"
        >
          <div v-if="isAgentTaskPage" class="leftChatSidebar">
            <ChatHistorySidebar
              :is-close="isClose"
            />
          </div>
          <div class="leftMenuHeader">
            <ul class="hz-header-info">
              <li class="message-item">
                <img
                  v-if="isDark"
                  src="../../assets/images/modules/menu/message-dark.svg"
                />
                <img
                  v-if="!isDark"
                  src="../../assets/images/modules/menu/message-light.svg"
                />
                <span v-if="!isClose">消息通知</span>
              </li>
              <hz-popover placement="right" width="auto" trigger="manual" :visible="false">
                <div class="user-info">
                  <div class="user-info-item">
                    <span class="label">岗位：</span>
                    <span class="value">{{ userInfo.nodeName || "" }}</span>
                  </div>
                  <div class="user-info-item">
                    <span class="label">工号：</span>
                    <span class="value">{{ userInfo.operNo || "用户" }}</span>
                  </div>
                  <div
                    class="identity-item"
                    @click="handleCommand('changeTheme')"
                  >
                    <img
                      v-if="isDark"
                      src="../../assets/images/modules/menu/setting-dark.svg"
                    />
                    <img
                      v-if="!isDark"
                      src="../../assets/images/modules/menu/setting-light.svg"
                    />
                    <span style="margin-left: 8px">外观设置</span>
                  </div>
                  <div class="identity-item" @click="handleCommand('out')">
                    <img
                      v-if="isDark"
                      src="../../assets/images/modules/menu/log-out-dark.svg"
                    />
                    <img
                      v-if="!isDark"
                      src="../../assets/images/modules/menu/log-out-light.svg"
                    />
                    <span style="margin-left: 8px">退出登录</span>
                  </div>
                </div>
                <template #reference>
                  <li class="header-avatar">
                    <img
                      style="width: 24px"
                      src="../../assets/images/modules/menu/smart-child.svg"
                    />
                    <span v-if="!isClose" id="user-span" class="user-span">{{
                      userInfo.operName || "用户"
                    }}</span>
                    <!-- <el-icon v-if="!isClose" class="expand-icon">
                      <MoreFilled />
                    </el-icon> -->
                  </li>
                </template>
              </hz-popover>
            </ul>
          </div>
        </HzLeftMenu1>
        <HzLeftMenu
          v-else
          :is-close="isClose"
          :has-chat-sidebar="isAgentTaskPage"
          @expand-menu="closeMenu"
        >
          <div v-if="isAgentTaskPage" class="leftChatSidebar">
            <ChatHistorySidebar
              :is-close="isClose"
            />
          </div>
          <div class="leftMenuHeader">
            <ul class="hz-header-info">
              <li class="message-item">
                <img
                  v-if="isDark"
                  src="../../assets/images/modules/menu/message-dark.svg"
                />
                <img
                  v-if="!isDark"
                  src="../../assets/images/modules/menu/message-light.svg"
                />
                <span v-if="!isClose">消息通知</span>
              </li>
              <hz-popover placement="right" width="auto" trigger="manual" :visible="false">
                <div class="user-info" style="pointer-events: none;">
                  <div class="user-info-item">
                    <span class="label">岗位：</span>
                    <span class="value">{{ userInfo.nodeName || "" }}</span>
                  </div>
                  <div class="user-info-item">
                    <span class="label">工号：</span>
                    <span class="value">{{ userInfo.operNo || "用户" }}</span>
                  </div>
                  <div
                    class="identity-item"
                    @click="handleCommand('changeTheme')"
                  >
                    <img
                      v-if="isDark"
                      src="../../assets/images/modules/menu/setting-dark.svg"
                    />
                    <img
                      v-if="!isDark"
                      src="../../assets/images/modules/menu/setting-light.svg"
                    />
                    <span style="margin-left: 8px">外观设置</span>
                  </div>
                  <div class="identity-item" @click="handleCommand('out')">
                    <img
                      v-if="isDark"
                      src="../../assets/images/modules/menu/log-out-dark.svg"
                    />
                    <img
                      v-if="!isDark"
                      src="../../assets/images/modules/menu/log-out-light.svg"
                    />
                    <span style="margin-left: 8px">退出登录</span>
                  </div>
                </div>
                <template #reference>
                  <li class="header-avatar">
                    <img
                      style="width: 24px"
                      src="../../assets/images/modules/menu/smart-child.svg"
                    />
                    <span v-if="!isClose" id="user-span" class="user-span">{{
                      userInfo.operName || "用户"
                    }}</span>
                    <!-- <img
                      v-if="!isClose"
                      class="expand-icon"
                      src="../../assets/images/modules/menu/record.svg"
                    /> -->
                    <!-- <el-icon v-if="!isClose" class="expand-icon">
                      <MoreFilled />
                    </el-icon> -->
                  </li>
                </template>
              </hz-popover>
            </ul>
          </div>
        </HzLeftMenu>
      </HzAside>
      <HzContainer style="position: relative" direction="vertical">
        <div class="expand-show" @click="closeMenu">
          <img
            v-if="isClose"
            src="../../assets/images/modules/menu/expand.svg"
          />
          <img v-else src="../../assets/images/modules/menu/collapse.svg" />
        </div>
        <HzHeader v-if="isTopWindow" height="40px">
          <HzNavTab></HzNavTab>
        </HzHeader>
        <HzMain id="HZMain">
          <div
            v-show="isShow"
            class="hz-main-content"
            :class="{ noshadow: noshadow }"
          >
            <div>
              <router-view v-slot="{ Component }">
                <keep-alive>
                  <component :is="Component" />
                </keep-alive>
              </router-view>
            </div>
          </div>
          <slot></slot>
        </HzMain>
      </HzContainer>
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
    </HzContainer>
  </HzContainer>
</template>
<script setup>
import { ref, onMounted, computed } from "vue";
import { useRouter, useRoute } from "vue-router";
import HzLeftMenu from "./components/HzLeftMenu/HzLeftMenu.vue";
import HzLeftMenu1 from "./components/HzLeftMenu/HzLeftMenu1.vue";
import HzNavTab from "./components/HzNavTab.vue";
import ChatHistorySidebar from "./components/HzLeftMenu/ChatHistorySidebar.vue"; 
import useAppStore from "@/stores/base/app";
import useUserStore from "@/stores/base/user";
import { storeToRefs } from "pinia";
import { useDark, useToggle } from "@vueuse/core";
import { MoreFilled } from "@element-plus/icons-vue";
defineOptions({
  name: "HzLayout2",
});

const isDark = useDark();

const router = useRouter();
const route = useRoute();
const appStore = useAppStore();
const userStore = useUserStore();

const { fullscreen, noshadow, exclude, cacheList, menuShowType, themeMode } =
  storeToRefs(appStore);
const { userInfo } = storeToRefs(userStore);

defineProps({
  isTopWindow: {
    type: Boolean,
    default: true,
  },
  isShow: Boolean,
});

const openQuick = ref(true);
const isClose = ref(false);
const closeMenu = () => {
  isClose.value = !isClose.value;
};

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
  console.log(command);
  if (command === "out") {
    // 点击退出登录
    userStore.setToken("");
    router.push({ path: "/login" });
  } else if (command === "changeTheme") {
    // 点击打开切换外观弹窗
    themeDialog.value = true;
  }
};
const isAgentTaskPage = computed(() => route.path === '/agentTask');
onMounted(() => {
  if (route.query.fullScreen === "y") {
    appStore.setFullscreen("y");
  } else {
    appStore.setFullscreen("n");
  }
});
</script>
<style lang="scss" src="@/styles/styleLayout/HzHeaderMenuBase.scss"></style>
<style scoped lang="scss">
// $aside: linear-gradient(180deg, #98e2d6 0%, #95d0f1 100%);
.el-container {
  width: 100%;
  height: 100%;
  background-color: var(--el-container-bg-color);
}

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

.el-header {
  padding: 0;
  background: var(--el-aside-bg-color);
  // box-shadow: 0px 2px 10px 0px rgba(31, 43, 68, 0.1);
  position: relative;
  z-index: 2003;
}

.el-aside {
  height: 100%;
  background: var(--el-aside-bg-color);
  color: #333;
  text-align: center;
  line-height: 200px;
  transition: width 0.5s linear;
  overflow-x: hidden;
  box-shadow: var(--el-aside-box-shadow);
  z-index: 2000;

  &.lack_nav {
    width: 56px !important;
  }

  // & ul {
  //     position: relative;
  //     height: 100%;
  //     text-align: left;
  //     border: none;
  //     // background-image: $aside;
  //     &.el-menu--collapse {
  //         width: unset;
  //     }

  //     & li {
  //         height: 40px;
  //         font-size: 16px;
  //         line-height: 40px;
  //         color: #6b8cae;
  //         cursor: pointer;

  //         &:last-child {
  //             position: absolute;
  //             bottom: 30px;
  //             width: 100%;
  //         }

  //         &:hover,
  //         &.active {
  //             font-weight: bold;
  //             color: #fff;
  //             @include color($primary-theme-color, "background");
  //         }
  //     }
  // }
}

// body > .el-container {
//   margin-bottom: 4rem;
// }

// .el-container:nth-child(5) .el-aside,
// .el-container:nth-child(6) .el-aside {
//   line-height: 26rem;
// }

// .el-container:nth-child(7) .el-aside {
//   line-height: 32rem;
// }
.leftMenuHeader {
  flex-shrink: 0;
  height: 88px;
  .hz-header-info {
    line-height: 20px;
    text-align: left;
    .message-item {
      color: var(--header-text-color);
      font-size: 14px;
      opacity: 0.65;
    }
    li {
      height: 40px;
      padding: 9px 0 9px 16px;
      display: flex;
      align-items: center;
      cursor: pointer;
      img {
        display: inline-block;
        margin-right: 12px;
      }
    }
    .header-avatar {
      position: relative;
      padding-left: 10px;
      color: var(--header-avatar-text-color);
      font-size: 14px;
      height: 48px;
      background: var(--header-avatar-bg-color);
      img {
        margin-right: 12px;
        width: 24px;
      }
      .expand-icon {
        transform: rotate(90deg);
        margin-left: auto;
        margin-right: 16px;
        font-size: 16px;
        opacity: 0.3;
        color: var(--top-menu-active-text-color);
      }
    }
  }

  .hz-header-right-content {
    li {
      float: left;
      height: 56px;
      line-height: 56px;
      position: relative;
      font-size: 13px;
      color: #fff;

      &:first-child {
        margin-right: 18px;
      }

      .message-alert {
        font-size: 28px;
        color: #6b8cae;
        padding: 0 6px;
        cursor: pointer;
        &:hover i {
          color: #fff;
        }
        :deep(.el-badge__content) {
          top: 18px;
          right: 12px;
          line-height: 16px;
          background: #f5222d;
          border-color: #f5222d;
        }
      }

      .header-right-tit {
        display: inline-flex;
        justify-content: center;
        align-items: center;
        height: 56px;
        line-height: 56px;
        margin: 0 8px 0 14px;
        padding: 0 6px 0 10px;
        cursor: pointer;
        i {
          font-size: 24px;
          width: 24px;
          height: 24px;
          line-height: 24px;
          color: #6b8cae;
          margin: -2px 0 0 2px;
        }
        &:hover {
          background: rgba(255, 255, 255, 0.2);
          // i,
          // span {
          //     // color: #fff;
          // }
        }
      }
    }
  }
}
.leftChatSidebar {
  flex: 1 1 0;
  min-height: 220px;
  overflow: hidden;
}
.expand-show {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  cursor: pointer;
  left: -4px;
  z-index: 2;
}
.user-info {
  width: 210px;
  margin-bottom: -10px;
  .user-info-item {
    display: flex;
    width: 100%;
    margin-bottom: 8px;
    padding: 0 4px;
  }
  div {
    font-family: SourceHanSansCN-Regular;
    font-size: 14px;
    line-height: 22px;
    font-weight: 400;
    .label {
      color: var(--user-popover-label-text-color);
      width: 24%;
    }
    .value {
      color: var(--user-popover-value-text-color);
      flex: 1;
    }
  }
}
.identity-item {
  display: flex;
  justify-content: center;
  align-items: center;
  border-top: 1px solid #e6effa;
  color: #3992bc;
  padding: 8px 10px;
  cursor: pointer;
}
</style>
