<!-- @author zhengjie -->
<template>
    <div class="icon-body">
        <el-input
            v-model="name"
            style="position: relative"
            clearable
            @clear="filterIcons"
            @input="filterIcons"
        >
            <!-- <i class="el-icon-search el-input__icon" /> -->
        </el-input>
        <div class="icon-list">
            <div
                v-for="(item, index) in filteredIconList"
                :key="index"
                @click="selectedIcon(item)"
            >
                <hz-icon>
                    <component :is="getNewIconName(item)" />
                </hz-icon>
                <span>{{ item }}</span>
            </div>
        </div>
    </div>
</template>

<script setup>
import { ref, computed } from "vue";
import { ICON_NAME_MAP, getNewIconName } from "@/utils/iconNameMap";

defineOptions({
    name: "IconSelect",
});

const emit = defineEmits(["selected"]);

const name = ref("");
const iconList = ref(Object.keys(ICON_NAME_MAP));

const filteredIconList = computed(() => {
    if (!name.value) {
        return iconList.value;
    }
    return iconList.value.filter((item) => item.includes(name.value));
});

const filterIcons = () => {
    // 过滤逻辑已在computed中处理
};

const selectedIcon = (name) => {
    emit("selected", name);
    document.body.click();
};

const reset = () => {
    name.value = "";
};
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.icon-body {
    width: 100%;
    padding: 10px;
    .icon-list {
        height: 200px;
        overflow-y: scroll;
        div {
            height: 30px;
            line-height: 30px;
            margin-bottom: -5px;
            cursor: pointer;
            width: 50%;
            float: left;
            // overflow: hidden;
        }
        i {
            display: inline-block;
            vertical-align: 0.5em;
            fill: currentColor;
        }
        span {
            // width:170px;
            display: inline-block;
            height: 30px;
            padding-left: 10px;
            vertical-align: -0.15em;
            fill: currentColor;
            overflow: hidden;
        }
    }
}
</style>
