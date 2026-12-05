<template>
  <hz-checkbox-group v-model="visible" v-bind="transAttrs" v-on="listeners">
    <hz-checkbox
      v-for="(v, i) in commonParams[selectKey]"
      :key="i"
      :disabled="
        disabledList.includes(
          v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value,
        )
      "
      :label="
        v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value
      "
    >
      {{ v[defaultProps.label] || v.label }}
    </hz-checkbox>
  </hz-checkbox-group>
</template>

<script setup>
import HzFormMixins from "../HzFormMixins";
import { ref, computed, toRefs } from "vue";
defineOptions({
  name: "HwzFormCheckbox",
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

const { disabled, attrs, $listeners, commonParams } = HzFormMixins.setup();

const visible = ref([]);

const transAttrs = computed(() => {
  return {
    disabled: Boolean(disabled.value),
    ...attrs.value,
  };
});

const listeners = computed(() => {
  return Object.assign({}, $listeners.value);
});

const emit = defineEmits(["input"]);

const initValue = (v) => {
  visible.value = v || [];
  emit("input", visible.value);
};
</script>

<style scoped></style>
