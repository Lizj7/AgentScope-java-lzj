<template>
  <HzPopover
    placement="bottom"
    trigger="hover"
    width="auto"
    :show-after="0"
    :hide-after="0"
    popper-class="hidepopper"
  >
    <template #reference>
      <div class="topMenuMore">
        <hz-icon class="topMenuMoreIcon"><MoreFilled /></hz-icon>
        <div class="topMenuMoreText">更多</div>
      </div>
    </template>
    <ul>
      <template v-for="(v, i) in menus">
        <template v-if="v.hideInTagNav === '0'">
          <li
            v-if="v.children && v.children.length && v.isLeaf !== '1'"
            :key="i"
          >
            <!-- 一级标题 -->
            <div :title="v.name" class="ellipsis">{{ v.name }}</div>
            <hr />
            <!-- 二级菜单 -->
            <ul>
              <template v-for="(vv, ii) in v.children">
                <template v-if="vv.hideInTagNav === '0'">
                  <li
                    v-if="
                      vv.children && vv.children.length && vv.isLeaf !== '1'
                    "
                    :key="ii"
                  >
                    <!-- 二级标题 -->
                    <div @click="vv.expand = !vv.expand">{{ vv.name }}</div>
                    <!-- 三级菜单 -->
                    <ul v-if="vv.expand" :key="ii">
                      <template v-for="(vvv, iii) in vv.children">
                        <template v-if="vvv.hideInTagNav === '0'">
                          <li
                            v-if="
                              vvv.children &&
                              vvv.children.length &&
                              vvv.isLeaf !== '1'
                            "
                            :key="iii"
                          >
                            <!-- 三级标题 -->
                            <div
                              :title="vvv.name"
                              class="ellipsis"
                              @click="vvv.expand = !vvv.expand"
                            >
                              {{ vvv.name }}
                            </div>
                            <!-- 四级菜单 -->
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
                            <!-- 三级标题 -->
                            <div :title="vvv.name" class="ellipsis">
                              {{ vvv.name }}
                            </div>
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
                    <!-- 二级标题 -->
                    <div :title="vv.name" class="ellipsis">{{ vv.name }}</div>
                  </li>
                </template>
              </template>
            </ul>
          </li>
          <li
            v-else
            :key="v.id"
            :class="isActive(v, route)"
            @click="openPage(v)"
          >
            <!-- 一级标题 -->
            <div :title="v.name" class="ellipsis" style="cursor: pointer">
              {{ v.name }}
            </div>
            <hr />
          </li>
        </template>
      </template>
    </ul>
  </HzPopover>
</template>
<script setup>
import { useRoute, useRouter } from "vue-router";
import useUserStore from "@/stores/base/user.js";
import { storeToRefs } from 'pinia';

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();

const { token, appName } = storeToRefs(userStore);

defineProps({
  menus: Array,
});

const emit = defineEmits(["open-page"]);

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
<style lang="scss">
.topMenuMore {
  width: 50px;
  text-align: center;
  line-height: 16px;
  height: 100%;
  padding: 12px 0 0 0;
  cursor: pointer;
  color: var(--header-text-color);
  opacity: 0.65;
  .topMenuMoreIcon {
    font-size: 18px;
  }
  .topMenuMoreText {
    font-size: 14px;
    line-height: 20px;
  }
}
.hidepopper {
  max-height: calc(100vh - 200px);
  margin-top: 0 !important;
  width: auto !important;
  z-index: 1200;
  overflow-y: auto;
  & > ul {
    display: flex;
    padding: 12px;

    // 一级菜单
    & > li {
      font-size: 14px;
      font-weight: bold;
      margin-right: 30px;
      color: var(--header-text-color);
      min-width: 120px;
      max-width: 150px;
      & > div {
        margin-bottom: 10px;
        text-align: center;
      }
      hr {
        margin-bottom: 8px;
      }
      & > ul {
        // 二级
        & > li {
          font-size: 14px;
          font-weight: normal;
          padding: 6px 0;
          color: var(--top-menu-text-color);
          cursor: pointer;
          & > ul {
            padding-left: 20px;
            // 三级
            & > li {
              font-size: 13px;
              padding: 10px 0 0;
              cursor: pointer;
              color: var(--top-sub-menu-text-color);
              & > ul {
                padding-left: 20px;
                // 四级
                & > li {
                  font-size: 13px;
                  padding: 8px 0 0;
                  cursor: pointer;
                  color: var(--top-sub-menu-text-color);
                  &.active {
                    font-weight: bold;
                    color: var(--top-menu-active-text-color);
                  }
                }
              }
              &.active {
                font-weight: bold;
                color: var(--top-menu-active-text-color);
              }
            }
          }
          &.active {
            font-weight: bold;
            color: var(--top-menu-active-text-color);
          }
        }
      }
      &.active {
        font-weight: bold;
        color: var(--top-menu-active-text-color);
      }
    }

    & > li:last-child {
      margin-right: 0;
    }
    .ellipsis {
      overflow: hidden;
      word-wrap: normal;
      white-space: nowrap;
      text-overflow: ellipsis;
    }
  }
}
</style>
