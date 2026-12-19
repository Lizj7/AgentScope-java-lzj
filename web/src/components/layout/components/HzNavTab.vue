<template>
  <div ref="navTab" class="hz-nav-tab">
    <div id="prev-wrap" @mousedown="prevPage" @mouseup="stopPage">
      <hz-icon size="18" :color="'var(--header-text-color)'">
        <DArrowLeft />
      </hz-icon>
    </div>
    <div id="nav-wrap" ref="navWrap">
      <ul ref="navWrapUl">
        <!-- <li
          v-if="appStore.menus[0].routerName === 'WelcomoIndex' || true"
          class="no-close"
          :class="{ active: activeIndex == -1 }"
          @click="openPage($event, welcomePage)"
          @contextmenu.prevent="openMenu($event, welcomePage)"
        >
          <div class="WelcomeIndex">
            <hz-icon v-if="welcomePage.meta.icon">
              <component :is="getNewIconName(welcomePage.meta.icon)" />
            </hz-icon>
            <span v-else>{{ welcomePage.meta.title || welcomePage.name }}</span>
          </div>
        </li> -->
        <li
          v-for="(v, i) in navList"
          ref="navWrapLi"
          :key="i"
          :class="{ active: i === activeIndex }"
          @click="openPage($event, v)"
          @contextmenu.prevent="openMenu($event, v)"
        >
          <div>
            <hz-icon v-if="v.meta.icon">
              <component :is="getNewIconName(v.meta.icon)" />
            </hz-icon>
            <span v-else>{{ reName(v) }}</span>
          </div>
          <hz-icon @click.stop="closePage(v)"><Close /></hz-icon>
        </li>
      </ul>
    </div>
    <ul
      v-show="visible"
      :style="{ left: left + 'px', top: top }"
      class="contextmenu"
    >
      <li
        v-if="contextmenuTab.name !== 'WelcomeIndex'"
        @click="closePages('current')"
      >
        关闭当前标签
      </li>
      <li @click="closePages('other')">关闭其他标签</li>
      <li @click="closePages('all')">关闭所有标签</li>
    </ul>
    <div id="next-wrap" @mousedown="nextPage" @mouseup="stopPage">
      <hz-icon size="18" :color="'var(--header-text-color)'">
        <DArrowRight />
      </hz-icon>
    </div>
    <div id="refresh" @click="handleRefresh">
      <hz-icon size="18" :color="'var(--header-text-color)'">
        <Refresh />
      </hz-icon>
    </div>
    <div
      v-if="fullscreen === 'n'"
      class="fullScreen"
      @click="handleFullScreen('y')"
    >
      <hz-icon size="18" :color="'var(--header-text-color)'">
        <FullScreen />
      </hz-icon>
    </div>
    <div
      v-else-if="fullscreen === 'y'"
      class="fullScreen"
      @click="handleFullScreen('n')"
    >
      <hz-icon size="18" :color="'var(--header-text-color)'">
        <BottomLeft />
      </hz-icon>
    </div>
  </div>
</template>
<script setup>
import { ref, nextTick, watch, onBeforeMount, onMounted, toRaw } from "vue";
import { useRouter, useRoute, onBeforeRouteUpdate } from "vue-router";
import useAppStore from "@/stores/base/app";
import { storeToRefs } from "pinia";
import { getNewIconName } from "@/utils/iconNameMap.js";
import { cloneDeep } from "lodash-es";
import { bus } from "@/utils/eventBus";

const router = useRouter();
const route = useRoute();
const appStore = useAppStore();

const { fullscreen, tagNavList, firstMenuId, navMode, menus } =
  storeToRefs(appStore);

const fromRoute = ref({});

const navTab = ref(null); // 组件的根节点
const pageTime = ref(null); // 标签滚动定时器
const navWrap = ref(null);
const navWrapUl = ref(null);

const left = ref(0);
const top = ref(0);
const visible = ref(false);
const activeIndex = ref(-1);
const contextmenuTab = ref({}); // 右键点击对象
const welcomePage = {
  fullPath: "/welcome/index",
  path: "/welcome/index",
  name: "WelcomeIndex",
  meta: {
    title: "欢迎页",
    icon: "el-icon-s-home",
  },
};
const navList = ref([]);
const setNavList = ref([]);

// tag 列表中存的是 vue-router 的 route 对象（含 matched/redirectedFrom 等
// 指向自身的循环引用），直接 JSON.stringify 会抛 "cyclic object value" 导致
// changeRoute 中断、导航栏渲染不出来。这里先拍平成纯数据再克隆。
const plainTags = () =>
  (tagNavList.value ?? []).map((t) => ({
    path: t.path,
    fullPath: t.fullPath,
    name: t.name,
    query: { ...(t.query || {}) },
    params: { ...(t.params || {}) },
    meta: { ...(t.meta || {}) },
  }));

/**
 * tab切换时，页面切换
 * @param e
 * @param obj 当前路由
 */
const openPage = (e, obj, com = false) => {
  setNavList.value = plainTags();
  appStore.tagNavChange(setNavList.value);
  if (!com) {
    router.push(obj);
  }
};

// tab右键显示菜单
const openMenu = (e, tab) => {
  contextmenuTab.value = tab;
  const menuMinWidth = 105,
    offsetLeft = navTab.value.getBoundingClientRect().left, // container margin left
    offsetWidth = navTab.value.offsetWidth, // container width
    maxLeft = offsetWidth - menuMinWidth, // left boundary
    left1 = e.clientX - offsetLeft + 15; // 15: margin right
  if (left1 > maxLeft) {
    left.value = maxLeft;
  } else {
    left.value = left1;
  }
  top.value = "calc(" + e.clientY + "px)";
  visible.value = true;
};

// 上一页
const prevPage = () => {
  let step = 1;
  const loop = () => {
    const left = parseInt(navWrapUl.value.style.left) || 0;
    if (left < 0) {
      navWrapUl.value.style.left = Math.min(0, left + step++) + "px";
      pageTime.value = window.setTimeout(loop, 10);
    }
  };
  pageTime.value = window.setTimeout(loop);
};

// 下一页
const nextPage = () => {
  let step = 1;
  const loop = () => {
    const left = parseInt(navWrapUl.value.style.left) || 0;
    if (
      navWrap.value.getBoundingClientRect().width <
      navWrapUl.value.getBoundingClientRect().width + left
    ) {
      navWrapUl.value.style.left =
        Math.max(
          left - step++,
          navWrap.value.getBoundingClientRect().width -
            navWrapUl.value.getBoundingClientRect().width,
        ) + "px";
      pageTime.value = window.setTimeout(loop, 10);
    }
  };
  pageTime.value = window.setTimeout(loop);
};

// 刷新页面
const handleRefresh = () => {
  appStore.setExclude(route.name);
  nextTick(() => {
    router.push({
      name: "Redirect",
      params: {
        path: route.fullPath,
        name: route.name,
      },
    });
  });
};

// 全屏操作
const handleFullScreen = (type) => {
  appStore.setFullscreen(type);
};

// 隐藏右键菜单
const closeMenu = () => {
  visible.value = false;
  contextmenuTab.value = {};
};

/**
 * 关闭当前页
 * @param obj 当前路由
 * @param to  指定跳转的路由，不要默认跳转到上一个路由
 */
const closePage = (obj, to) => {
  const navList1 = [...tagNavList.value];
  const type = "fullPath";
  let index, ii;
  if (!obj.fullPath) {
    index = navList.value.findIndex((e) => e["name"] === obj["name"]);
    ii = navList1.findIndex((e) => e["name"] === obj["name"]);
  } else {
    index = navList.value.findIndex((e) => e[type] === obj[type]);
    ii = navList1.findIndex((e) => e[type] === obj[type]);
  }
  const length = navList.value.length;
  navList.value.splice(index, 1);
  navList1.splice(ii, 1);
  if (index < 0) {
    router.push(to);
    return;
  }
  if (to) {
    router.push(to);
  } else if (index < activeIndex.value) {
    // 关闭当前页
    activeIndex.value--;
  } else if (index === activeIndex.value) {
    if (length > 1 && index !== 0) {
      activeIndex.value--;
      router.push(navList.value[activeIndex.value]);
    } else {
      activeIndex.value = -1;
      router.push(welcomePage.path);
    }
  }
  appStore.tagNavChange(navList1);
};

/**
 * 右键菜单点击事件触发方法
 * @param type     current：关闭当前tab    other：关闭其他tab    all：关闭所有tab
 */
const closePages = (type) => {
  let navList1 = [];
  if (navMode.value === "3") {
    navList1 = tagNavList.value.filter((item) => {
      return item.meta.firstMenuId !== firstMenuId.value;
    });
  }
  switch (type) {
    case "current":
      closePage(contextmenuTab.value);
      break;
    case "other": {
      const index = navList.value.findIndex(
        (item) => item.fullPath === contextmenuTab.value.fullPath,
      ); // 获取右键所在tab序号
      if (index < 0) {
        navList.value = [];
        router.push(welcomePage.path);
      } else {
        const obj = navList.value[index];
        navList.value = [obj];
        activeIndex.value = 0;
        navList1 = [...navList1, ...navList.value];
        router.push(navList.value[activeIndex.value]);
      }
      appStore.tagNavChange(navList1);
      break;
    }
    case "all":
      navList.value = [];
      router.push(welcomePage.path);
      appStore.tagNavChange(navList1);
      break;
    default:
      break;
  }
};

const stopPage = () => {
  window.clearTimeout(pageTime.value);
  pageTime.value = null;
};

const reName = (v) => {
  const {
    meta,
    name,
    query: { title = "外部链接" },
  } = v;
  if (["HwzIframePage"].includes(name)) {
    return title.length > 6 ? title.slice(0, 6) + "..." : title;
  }
  return meta.title;
};

/**
 * 重置tagNav区域
 * @param index navList下标（-1 不存在navList）
 * */
const initTagNavPane = (index) => {
  nextTick(() => {
    let left = parseInt(navWrapUl.value.style.left) || 0,
      allTagWidth = 0,
      activeTagWidth = 0;
    [...navWrapUl.value.children].forEach((item, i) => {
      if (i <= activeIndex.value) {
        allTagWidth += item.offsetWidth;
      } else if (i === activeIndex.value + 1) {
        activeTagWidth = item.offsetWidth;
      }
    });
    if (navWrapUl.value.offsetWidth < navWrap.value.offsetWidth) {
      navWrapUl.value.style.left = "0px";
    } else if (index > -1) {
      const offset = left + allTagWidth,
        temp = navWrap.value.offsetWidth - left;
      if (offset < 0) {
        navWrapUl.value.style.left = -allTagWidth + "px";
      } else if (temp < allTagWidth + activeTagWidth) {
        navWrapUl.value.style.left =
          -(allTagWidth + activeTagWidth - navWrap.value.offsetWidth) + "px";
      }
    } else {
      // 新页面
      const offset = allTagWidth + activeTagWidth - navWrap.value.offsetWidth;
      if (offset > 0) {
        navWrapUl.value.style.left = -offset + "px";
      }
    }
  });
};

const changeRoute = (to) => {
  if (to.path === welcomePage.path || to.meta.hideInTagNav) {
    activeIndex.value = -1;
    if (to.path === welcomePage.path) {
      nextTick(() => {
        navWrapUl.value.style.left = "0px";
      });
    }
    return;
  }
  nextTick(() => {
    let navList1 = plainTags(),
      index;
    navList1.forEach((item, eq) => {
      if (item.name === to.name) {
        if (["HwzIframePage"].includes(to.name)) {
          if (item.fullPath === to.fullPath) {
            index = eq;
          }
        } else {
          index = eq;
        }
      }
    });
    if (index > -1) {
      // 非 HwzIframePage 路由：name 匹配即更新 tab 信息（含 fullPath/query），
      // 确保页面内 router.replace 改变 query 后 tab 同步更新，切回时参数不丢失
      if (!["HwzIframePage"].includes(to.name) || navList1[index].fullPath === to.fullPath) {
        navList1[index] = to;
        appStore.tagNavChange(navList1);
      }
      activeIndex.value = index;
    } else if (to.meta && !to.meta.hideInTagNav) {
      // 新开页面
      let i = navList1.findIndex((e) => e.fullPath === fromRoute.value);
      navList1.splice(++i, 0, to);
      appStore.tagNavChange(navList1);
      activeIndex.value = navList1.findIndex((e) => e.fullPath === to.fullPath);
    } else {
      activeIndex.value = 9999;
    }
    initTagNavPane(index);
    openPage(event, to, true);
  });
};

/**
 * navMode === 3 时，默认tagNav只展示当前一级菜单下的页面
 * */
const filterTagNavList = () => {
  if (navMode.value === "3") {
    navList.value = tagNavList.value.filter((item) => {
      return item.meta.firstMenuId === firstMenuId.value;
    });
  } else {
    navList.value = plainTags();
  }
};

watch(
  () => route.path,
  (to, from) => {
    fromRoute.value = from;
    changeRoute(route);
  },
  { immediate: true },
);

onBeforeRouteUpdate((to, from) => {
  fromRoute.value = from.fullPath;
  changeRoute(to);
});

watch(visible, (value) => {
  // 点击关闭右键菜单
  if (value) {
    document.body.addEventListener("click", closeMenu);
  } else {
    document.body.removeEventListener("click", closeMenu);
  }
});

// navMode非 3 时，不需要监听
watch(
  tagNavList,
  () => {
    filterTagNavList();
  },
  { immediate: true },
);

watch(firstMenuId, () => {
  filterTagNavList();
});

onBeforeMount(() => {
  filterTagNavList();
});

onMounted(() => {
  bus.on("closePage", ({ page, to }) => {
    closePage(page, to);
  });
  // 逻辑
});
</script>
<style lang="scss" scoped>
.WelcomeIndex {
  display: flex !important;
}
</style>
<style scoped lang="scss" src="../../../styles/styleLayout/HzNavTab.scss"></style>
