<template>
  <hz-select
    v-bind="transAttrs"
    ref="hzselect"
    v-model="visible"
    :popper-append-to-body="appendToBody"
    v-on="listeners"
  >
    <hz-checkbox
      v-if="canCheckAll && transAttrs.multiple && commonCup.length"
      v-model="checked"
      :disabled="checkAllDisabled"
      class="hwz-select-all"
      :class="{ selected: checked }"
      @change="onToggleAll"
    >
      全选
    </hz-checkbox>
    <template v-for="(v, i) in commonCup">
      <hz-option
        v-if="filterFunction ? filterFunction(v) : true"
        :key="i"
        :disabled="disabledList.includes(v[defaultProps.value] ?? v.value)"
        :value="v[defaultProps.value] ?? v.value"
        :label="v[defaultProps.label] || v.label"
      />
    </template>
  </hz-select>
</template>

<script setup>
import { ref, computed, watch, nextTick } from "vue";
import HzFormMixins from "../HzFormMixins";
defineOptions({
  name: "HwzFormSelect",
});
const props = defineProps({
  disabledList: {
    type: Array,
    default: () => [],
  },
  selectKey: {
    type: String,
    required: true,
  },
  defaultProps: {
    type: Object,
    default: () => ({
      label: "sortName",
      value: "sortNo",
    }),
  },
  multiple: Boolean,
  isString: Boolean,
  filterFunction: Function,
  filterList: {
    type: Array,
    default: () => [],
  },
  options: Array,
  appendToBody: {
    type: Boolean,
    default: true,
  },
  canCheckAll: Boolean,
  checkAllDisabled: Boolean,
  disabled: Boolean,
});

const emit = defineEmits(["input"]);

const { commonParams, attrs } = HzFormMixins.setup();
const hzselect = ref();
const checked = ref(false);
const visible = ref(props.multiple ? [] : undefined);

function initValue(v) {
  if (props.isString) {
    if (v) {
      visible.value = typeof v === "string" ? v.split(",") : v;
    } else {
      nextTick(() => {
        if (hzselect.value?.selectedLabel) {
          hzselect.value.selectedLabel = "";
        }
      });
      visible.value = props.multiple ? [] : "";
    }
    emit("input", visible.value?.toString());
  } else {
    visible.value = v !== undefined ? v : props.multiple ? [] : "";
    emit("input", visible.value);
  }
}

const transAttrs = computed(() => ({
  disabled: Boolean(props.disabled),
  clearable: true,
  placeholder: "请选择",
  multiple: Boolean(props.multiple),
  ...attrs,
}));

const listeners = computed(() => ({
  input: initValue,
}));

const commonCup = computed(() => {
  let res = props.options;
  // 添加对commonParams中是否有selectKey的检查
  if (
    !res &&
    commonParams &&
    props.selectKey &&
    commonParams[props.selectKey]
  ) {
    res = commonParams[props.selectKey];
  }
  if (res && props.filterList?.length) {
    res = res.filter(
      (e) => !props.filterList?.includes(e[props.defaultProps.value]),
    );
  }
  return res || []; // 保证总是返回数组
});

watch([commonCup, visible], ([cupValues, visibleValue]) => {
  if (props.canCheckAll && (cupValues || []).length) {
    const isAllSelected =
      typeof visibleValue === "string"
        ? (visibleValue || "").split(",").length === cupValues.length
        : (visibleValue || []).length === cupValues.length;
    checked.value = Boolean(isAllSelected);
  }
});

function onToggleAll(v) {
  if (v) {
    const list = commonCup.value.map((item) => item[props.defaultProps.value]);
    visible.value = props.isString
      ? list.join()
      : props.multiple
        ? list
        : list.join();
  } else {
    hzselect.value?.handleClearClick(document.createEvent("Event"));
    visible.value = props.isString ? "" : props.multiple ? [] : "";
  }
  emit("input", visible.value);
}
</script>

<style scoped lang="scss">
.hwz-select-all {
  width: 100%;
  height: 32px;
  line-height: 32px;
  font-size: 13px;
  padding: 0 8px 0 8px;
  ::v-deep .el-checkbox__inner {
    width: 16px;
    height: 16px;
    &::after {
      left: 5px;
      top: 2px;
    }
  }
  ::v-deep .el-checkbox__label {
    padding-left: 4px;
    font-weight: 700;
  }
  &:hover {
    background: #ddedfc;
  }
  &.selected {
    background: #f4f7ff;
  }
}
</style>
