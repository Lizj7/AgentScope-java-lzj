<template>
  <div v-bind="transAttrs" class="hwz-btn">
    <hz-button
      v-for="(v, i) in commonParams[selectKey]"
      :key="i"
      :class="
        visible.includes(
          v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value,
        )
          ? 'hwz-btn-primary'
          : 'hwz-btn-default'
      "
      :disabled="
        transAttrs.disabled ||
        disabledList.includes(
          v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value,
        )
      "
      @click="
        onToggle(
          v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value,
        )
      "
    >
      {{ v[defaultProps.label] || v.label }}
    </hz-button>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";
import HzFormMixins from "../HzFormMixins";
defineOptions({
  name: "HwzFormButtonList",
});
const props = defineProps({
  //自定义props
  disabledList: {
    type: Array,
    default: () => [],
  },
  selectKey: {
    type: String,
    required: true,
  },
  defaultProps: {
    default() {
      return {
        label: "sortName",
        value: "sortNo",
      };
    },
  },
});

const visible = ref([]);
const emit = defineEmits(["input", "change"]);

const transAttrs = computed(() => ({
  disabled: Boolean(props.disabled),
  ...props.attrs,
}));

// methods
const initValue = (v) => {
  visible.value = v || [];
  emit("input", visible.value);
  emit("change", visible.value);
};

const onToggle = (v) => {
  if (visible.value.includes(v)) {
    const index = visible.value.findIndex((item) => item === v);
    visible.value.splice(index, 1);
  } else {
    visible.value.push(v);
  }
};

// expose public methods
defineExpose({
  initValue,
});
</script>

<style scoped lang="scss">
@use "@/styles/base/variables" as vars;
.hwz-btn {
  button {
    background-color: #fff !important;
    margin-bottom: 8px;
    margin-left: 0;
    margin-right: 10px;
  }
  &-primary {
    color: vars.$theme !important;
    border-color: vars.$theme !important;
  }
  &-default {
    color: #445c86 !important;
    border-color: #cddbee !important;
  }
}
</style>
