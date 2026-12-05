<template>
  <hz-tooltip
    v-if="!!computedTitle"
    :content="computedTitle"
    placement="bottom"
  >
    <hz-input
      v-model="visible"
      :type="inputType"
      v-bind="transAttrs"
      v-on="listeners"
    >
      <template v-if="append" #append>{{ append }}</template>
    </hz-input>
  </hz-tooltip>
  <hz-input
    v-else
    v-model="visible"
    :type="inputType"
    v-bind="transAttrs"
    v-on="listeners"
  >
    <template v-if="append" #append>{{ append }}</template>
  </hz-input>
</template>

<script setup>
/* eslint-disable vue/valid-v-on */
import { computed, ref } from "vue";
import HzFormMixins from "../HzFormMixins";
defineOptions({
  name: "HwzFormInput",
});

const emit = defineEmits(["update:modelValue", "input"]);
const props = defineProps({
  //自定义props
  append: {
    type: String,
  },
  placeholder: String,
  maxlength: Number,
  rows: Number,
  showWordLimit: {
    type: Boolean,
    default: true,
  },
  // ...HzFormMixins.props,
  value: {},
  attrs: {
    type: Object,
    default: () => ({}),
  },
  search: Boolean,
  type: {
    //组件名
    type: String,
    required: true,
  },
  span: Number,
  prop: {
    type: String,
    required: true,
  },
  commonParams: {
    type: Object,
    default: () => ({}),
  },
  disabled: Boolean,
  details: Boolean,
});
const { type, disabled, attrs: $attrs } = HzFormMixins.setup(props, emit);
const visible = ref(undefined);

function initValue(v) {
  visible.value = type === "input" ? (v || "").trim() : v || "";
  emit("input", visible.value);
}

defineExpose({
  initValue,
});

const inputType = computed(() => {
  if (type === "input") {
    return "text";
  } else if (type === "textarea") {
    return "textarea";
  }
  return "";
});

const transAttrs = computed(() => {
  let obj = {};
  if (type === "input") {
    obj = {
      placeholder: props.placeholder || "请输入",
      maxlength: props.maxlength,
      showWordLimit: true,
      clearable: !props.maxlength,
    };
  } else if (type === "textarea") {
    obj = {
      placeholder: props.placeholder || "请输入文本",
      maxlength: props.maxlength || 500,
      showWordLimit: props.showWordLimit,
      rows: props.rows || 4,
      resize: "none",
      clearable: true,
    };
  }
  return {
    disabled: Boolean(disabled),
    ...obj,
    ...$attrs,
  };
});

const listeners = computed(() => {
  return {
    "update:modelValue": (value) => {
      visible.value = value;
      emit("update:modelValue", value);
    },
    ...$attrs,
  };
});

const computedTitle = computed(() => {
  return disabled && type === "input" && visible.value ? visible.value : null;
});
</script>

<style scoped></style>
