<template>
  <ul>
    <template v-for="(vv, ii) in menus">
      <template v-if="vv.hideInTagNav === '0'">
        <li
          v-if="
            vv.children &&
            vv.children.length &&
            vv.isLeaf !== '1' &&
            vv.hideInTagNav === '0'
          "
          :key="ii"
        >
          <!-- 二级标题 -->
          <div
            :title="vv.name"
            class="ellipsis"
            @click="vv.expand = !vv.expand"
          >
            {{ vv.name }}
          </div>
          <!-- 三级 -->
          <ul v-if="vv.expand" :key="ii">
            <template v-for="(vvv, iii) in vv.children">
              <template v-if="vvv.hideInTagNav === '0'">
                <li
                  v-if="
                    vvv.children &&
                    vvv.children.length &&
                    vvv.isLeaf !== '1' &&
                    vvv.hideInTagNav === '0'
                  "
                  :key="iii"
                >
                  <!-- 三级标题 -->
                  <div @click="vvv.expand = !vvv.expand">{{ vvv.name }}</div>
                  <!-- 四级 -->
                  <ul v-if="vvv.expand" :key="iii">
                    <li
                      v-for="vvvv in vvv.children"
                      :key="vvvv.id"
                      :class="isActive(vvvv, route)"
                      @click="openPage(vvvv)"
                    >
                      <!-- 四级标题 -->
                      <div>{{ vvvv.name }}</div>
                    </li>
                  </ul>
                </li>
                <li
                  v-else
                  :key="vvv.id"
                  :class="isActive(vvv, route)"
                  @click="openPage(vvv)"
                >
                  <div>{{ vvv.name }}</div>
                </li>
              </template>
            </template>
          </ul>
        </li>
        <li
          v-else
          :key="vv.id"
          :class="isActive(vv, route)"
          @click="openPage(vv)"
        >
          <div :title="vv.name" class="ellipsis">{{ vv.name }}</div>
        </li>
      </template>
    </template>
  </ul>
</template>
<script setup>
import { useRoute, useRouter } from "vue-router";
import useUserStore from "@/stores/base/user.js";
import { storeToRefs } from "pinia";

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();

const { appName, token } = storeToRefs(userStore);

defineProps({
  menus: Array,
});

const emit = defineEmits(["openPage"]);

const framesName = [
  "MenuManage",
  "RoleManage",
  "UserManage",
  "ParamsManage",
  "PublicDictionaries",
  "Mail"
];

// 过滤器
const isActive = (row, routeInfo) => {
  if (routeInfo.name === "HwzIframePage") {
    const {
      query: { src = "" },
    } = routeInfo;
    return src.startsWith(row.path) ? "active" : null;
  }
  return routeInfo.path === row.path ? "active" : null;
};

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

const openPage = (item) => {
  const index = setIndex(item, framesName);
  if (index.startsWith("/") && !index.startsWith("/riskAgentWeb")) {
    router.push(index);
  } else {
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
  }
};
</script>
