<template>
  <hz-select
    ref="hzselect"
    v-model="visible"
    :popper-append-to-body="appendToBody"
    v-bind="transAttrs"
    v-on="listeners"
  >
    <template v-for="(v, i) in commonParams[selectKey]">
      <hz-option
        v-if="filterFunction ? filterFunction(v) : true"
        :key="i"
        :disabled="disabledList.includes(v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value)"
        :value="v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value"
        :label="v[defaultProps.label] || v.label"
      >
      </hz-option>
    </template>
  </hz-select>
</template>

<script setup>
import { ref, computed, useAttrs } from 'vue';

const props = defineProps({
  disabledList: {
    type: Array,
    default: () => []
  },
  commonParams: {
    type: Array,
    default: () => []
  },
  selectKey: {
    type: String,
    required: true
  },
  defaultProps: {
    type: Object,
    default: () => ({
      label: 'sortName',
      value: 'sortNo'
    })
  },
  multiple: Boolean,
  disabled: Boolean,
  // 过滤展示return boolean
  filterFunction: Function,
  appendToBody: {
    type: Boolean,
    default: true
  },
});

const emit = defineEmits(['input', 'changeAllItem']);

const attrs = useAttrs();

const visible = ref(props.multiple ? [] : undefined);

const transAttrs = computed(() => {
  return {
    disabled: Boolean(props.disabled),
    clearable: true,
    placeholder: '请选择',
    multiple: Boolean(props.multiple),
    ...attrs
  };
});

const listeners = computed(() => {
  return Object.assign({}, attrs);
});

const initValue = (v) => {
  visible.value = props.multiple ? (v || []) : (v || "");
  emit('changeAllItem', visible.value, props.options || props.commonParams[props.selectKey]);
  emit('input', visible.value);
};

defineExpose({
  initValue,
});

</script>