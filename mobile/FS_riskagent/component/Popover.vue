<template>
  <van-popover v-model:show="visible" :offset="[0, 10]" placement="top-start" teleport="body" v-bind="$attrs" :style="`--van-popover-light-background:${theme}`">
    <div class="select-list">
      <div class="select-header">
        <slot name="selectHeader" />
      </div>
      <div class="item-box" :style="{ maxHeight: maxHeight }">
        <template v-if="showContent">
          <slot name="content" />
        </template>
        <template v-if="!showContent">
          <div
            class="select-item"
            v-for="actionsItem in actions"
            @click="handleSelect(actionsItem)"
            :key="actionsItem.text"
            :style="{
              opacity: actionsItem?.disabled ? '0.5' : '1',
              ...actionStyle,
            }"
          >
            <img class="select-icon" v-if="actionsItem.icon" :src="actionsItem.icon" alt="" />
            <van-icon :size="actionsItem?.iconSize" v-if="actionsItem?.vanIcon" :name="actionsItem?.vanIcon" :color="actionsItem?.iconColor" />
            <div class="select-text-box" :style="actionTextStyle">
              <span :style="actionsItem?.style || {}" :class="['select-text', { active: activeId.includes(actionsItem.value) }]">
                {{ actionsItem.text }}
              </span>
              <span class="tips" v-if="actionsItem">{{ actionsItem.tips }}</span>
            </div>
            <van-icon style="margin-left: 5px" name="success" color="#248CF5" v-if="showSuccess && activeId.includes(actionsItem.value)" size="18" />
          </div>
        </template>
      </div>
    </div>
    <template v-for="(_, name) in $slots" #[name]="slotData" :key="name">
      <slot :name="name" v-bind="slotData || {}"></slot>
    </template>
  </van-popover>
</template>
<script setup>
import { ref, onMounted, reactive, watch, computed } from "vue";
const emits = defineEmits(["handleSelect", "update:modelValue"]);
const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false,
  },
  actions: { type: Array, default: () => [] },
  theme: { type: String, default: "#fff" },
  actionStyle: {
    type: Object,
    default: {
      width: "fit-content",
    },
  },
  actionTextStyle: {
    type: Object,
    default: {},
  },
  showContent: {
    type: Boolean,
    default: false,
  },
  activeId: {
    type: Array,
    default: [],
  },
  showSuccess: {
    type: Boolean,
    default: false,
  },
  defaultHide: {
    type: Boolean,
    default: true,
  },
  // 最大高度，可以传 CSS 单位，例如 '50vh' 或 '300px'
  maxHeight: {
    type: String,
    default: "50vh",
  },
});
let visible = computed({
  get: () => props.modelValue,
  set: (val) => {
    emits("update:modelValue", val);
  },
});
const handleSelect = (data) => {
  if (props.defaultHide) {
    visible.value = !visible.value;
  }
  emits("handleSelect", data);
};
</script>
<style lang="scss" scoped>
.select-icon {
  width: 30px;
  margin-right: 10px;
}

.select-text {
  font-size: 27px;
}

.active {
  color: #1989fa;
}
.tips {
  font-size: 22px;
  color: #8d8d8d;
}
.select-list {
  .item-box {
    padding: 15px;
    overflow: auto;
    -webkit-overflow-scrolling: touch; /* iOS 平滑滚动 */
  }
}

.select-item {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  min-height: 30px; /* 确保最小高度与图标一致 */
  .select-text-box {
    display: flex;
    align-items: center;
    padding-left: 10px;
    height: 100%;
    width: 100%;
  }
  .select-text-box:last-child {
    border-bottom: none;
  }
}
.select-item:last-child {
  border-bottom: none;
  margin-bottom: 0;
}
</style>
