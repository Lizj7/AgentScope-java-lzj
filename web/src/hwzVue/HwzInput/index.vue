<template>
  <hz-input
    v-model="visible"
    :type="inputType"
    v-bind="transAttrs"
    v-on="listeners"
  >
    <template v-if="append" #append>
      {{ append }}
    </template>
  </hz-input>
</template>

<script setup>
import { ref, computed, useAttrs } from "vue";

const props = defineProps({
  append: {
    type: String,
  },
  placeholder: String,
  maxlength: Number,
  type: {
    type: String,
    default: "input",
  },
  disabled: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits(["input"]);

const visible = ref(undefined);
const attrs = useAttrs();

const inputType = computed(() => {
  if (props.type === "input") {
    return "text";
  } else if (props.type === "textarea") {
    return "textarea";
  }
  return "";
});

const transAttrs = computed(() => {
  let obj = {};
  if (props.type === "input") {
    obj = {
      placeholder: props.placeholder || "请输入",
      maxlength: props.maxlength,
      showWordLimit: true,
      clearable: !props.maxlength,
    };
  } else if (props.type === "textarea") {
    obj = {
      placeholder: props.placeholder || "请输入文本",
      maxlength: props.maxlength || 500,
      showWordLimit: true,
      rows: 4,
      resize: "none",
      clearable: true,
    };
  }
  return {
    disabled: Boolean(props.disabled),
    ...obj,
    ...attrs,
  };
});

const listeners = computed(() => {
  return Object.assign({}, attrs);
});

const initValue = (v) => {
  visible.value = props.type === "input" ? (v || "").trim() : v || "";
  emit("input", visible.value);
};

defineExpose({
  initValue,
});
</script>
