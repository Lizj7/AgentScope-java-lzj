<template>
  <!-- element-plus按需后i18n处理 此处也可设置其他全局配置 如：size z-index -->
  <el-config-provider :locale="zhCn">
    <div id="app">
      <router-view />
    </div>
  </el-config-provider>
</template>

<script setup>
import zhCn from "element-plus/es/locale/lang/zh-cn";
import { useDark, useToggle } from "@vueuse/core";
import useAppStore from "@/stores/base/app";

const appStore = useAppStore();

// 初始化主题
function initTheme() {
  const isDark = useDark();
  const toggleTheme = useToggle(isDark);
  const themeMode = 'light';
  if (themeMode === 'dark') {
    toggleTheme(true);
  } else if (themeMode === 'light') {
    toggleTheme(false);
  } else if (themeMode === 'auto') {
    // 自动模式逻辑
    const hours = new Date().getHours()
    const shouldBeDark = hours < 8 || hours >= 18
    toggleTheme(shouldBeDark);
  }
  appStore.setTheme(themeMode);
};

initTheme();
</script>

<style lang="scss">
.dark {
  ::-webkit-scrollbar {
    background-color: #000000;
  }
}
::-webkit-scrollbar {
  width: 5px;
  height: 8px;
  background-color: #e5e4d4;
}
::-webkit-scrollbar-thumb {
  /*::-webkit-scrollbar-track*/
  border-radius: 8px;
  background-color: #777777;
  &:hover {
    background-color: #333333;
  }
}
* {
  scrollbar-color: #777777 #e5e4d4;
  scrollbar-width: thin;
}
#app {
  width: 100%;
  height: 100vh;
}
</style>
