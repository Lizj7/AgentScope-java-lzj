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
            'submenu-title':
                isCollapse && findItemByIndex(item.children, activeTag),
            submenuPadding: true,
        }"
        :index="String(item.id)"
    >
        <template #title>
            <hz-icon
                v-if="!child"
                :style="
                    findItemByIndex(item.children, activeTag)
                        ? 'color:#3992BC'
                        : ''
                "
            >
                <component :is="getNewIconName(item.icon)" />
            </hz-icon>
            <span
                :style="child ? 'margin-left: 20px;' : ''"
                :class="{
                    'submenu-title_active': findItemByIndex(
                        item.children,
                        activeTag
                    ),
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
            :class="{ 'child-li': child }"
            :index="setIndex(item, framesName)"
        >
            <hz-icon v-if="!child">
                <component :is="getNewIconName(item.icon)" />
            </hz-icon>
            <template #title>
                <span
                    :style="child ? 'margin-left: 20px;' : ''"
                    :title="item.name"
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
    }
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
    const { path, name, routerName, id } = menu;
    // 本地路由：path 以 / 开头且不是 http 外链，且 routerName 不在 framesName 中
    if (path && path.startsWith("/") && !path.startsWith("http") && !framesNameInfo.includes(routerName)) {
        return path;
    }
    // 外链页面（含 framesName 中的和完整 HTTP URL 的）：统一包装为 JSON
    return JSON.stringify({
        title: name,
        id: routerName || String(id),
        path,
    });
};
</script>
<style lang="scss" scoped></style>
