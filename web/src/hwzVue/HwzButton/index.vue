<template>
  <div class="inline">
    <DocLink
      v-if="hasDocLink"
      class="img-doc-link"
      :link-params="manualLinkOutlineList[menuId]"
    />
    <i
      v-else-if="$attrs.msg"
      class="elIconClass"
      :class="$attrs.iconClass"
      @click="open"
    />

    <hz-button
      :type="$attrs.type"
      :loading="$attrs.loading"
      :icon="$attrs.icon"
      :disabled="$attrs.disabled"
      @click="handleClick"
    >
      <slot>{{ $attrs.value }}</slot>
    </hz-button>
  </div>
</template>
<script setup>
import { computed, useAttrs } from "vue";
import useAppStore from "@/stores/base/app";
import DocLink from "components/base/HzDocLink/DocLink.vue";
import { ElNotification } from "element-plus";

defineOptions({
  name: "HwzButton",
});
const emit = defineEmits(["handleClick"]);
const $attrs = useAttrs();
const props = defineProps({
  menuId: {
    type: Number,
  },
  noConsole: {
    type: Boolean,
    default: false,
  },
  methodsKey: {
    type: String,
  },
});

const appStore = useAppStore();
const manualLinkOutlineList = computed(() => appStore.manualLinkOutlineList);
const hasDocLink = computed(
  () => props.menuId && manualLinkOutlineList.value[props.menuId],
);

// 保留原有调试日志
// if (!props.menuId && !props.noConsole) {
//     console.group(
//         `按钮是否需要权限控制？`,
//         "display:inline-block;margin-left:2px;margin-right:2px;font-style: italic",
//         "font-style: default"
//     );
//     console.log(`需要：请给hwz-button组件传递%cmenuId！`, "color:orange");
//     console.log(`不需要：请忽略这条提示或者传noConsole为true隐藏提示`);
//     console.groupEnd();
// }

const handleClick = () => {
  emit(props.methodsKey || "handleClick");
};

const open = () => {
  const msg = props.msg || "暂无描述信息";
  ElNotification({
    title: "提示",
    message: msg,
    duration: 3000,
    type: "info",
  });
};

const openDoc = () => {
  if (!hasDocLink.value) {
    return;
  }

  const { start, end, fileSerialNo, manualNo } =
    manualLinkOutlineList.value[props.menuId];
  window.openWebOffice?.({
    remark: 0,
    fileSerialNo,
    isSplit: true,
    splitType: "RANGE",
    ranges: [{ start, end }],
    onlineParams: {
      manualNo,
    },
  });
};

defineExpose({
  open,
  openDoc,
});
</script>
<style lang="scss" scoped>
.inline {
  display: inline-block;
  position: relative;
  margin-right: 10px;
  border: none;
  button {
    margin-bottom: 0;
    height: 32px;
  }
}
.elIconClass {
  position: absolute;
  right: -8px;
  top: -8px;
  background: #fff;
  border-radius: 8px;
  font-size: 16px;
  color: #ffb86b;
  z-index: 2000;
  cursor: pointer;
  &:hover {
    box-shadow: 0 1px 4px 0 rgba(23, 128, 224, 0.21);
    opacity: 0.75;
  }
}
.img-doc-link {
  position: absolute;
  right: -8px;
  top: -8px;
  width: 15px;
  height: 15px;
  background-color: #fff;
  border-bottom-left-radius: 4px;
  z-index: 2002;
  cursor: pointer;
  &:hover {
    box-shadow: 0 1px 4px 0 rgba(23, 128, 224, 0.21);
  }
}
</style>
