<template>
  <hz-radio-group
    v-model="selectedValue"
    v-bind="transAttrs"
    v-on="listeners">
    <hz-radio
      v-for="(item, index) in filteredOptions"
      :key="getItemValue(item) || index"
      :disabled="isItemDisabled(item)"
      :label="getItemLabel(item)"
      :value="getItemValue(item)">
      {{ getItemLabel(item) }}
    </hz-radio>
  </hz-radio-group>
</template>

<script setup>
import { ref, computed, useAttrs, watch } from 'vue';

const props = defineProps({
  // 选项数据源
  options: {
    type: Array,
    default: () => []
  },
  // 禁用项的值数组
  disabledList: {
    type: Array,
    default: () => []
  },
  // 默认属性映射配置
  defaultProps: {
    type: Object,
    default: () => ({
      label: 'sortName',
      value: 'sortNo',
      disabled: 'disabled'
    })
  },
  // 当前选中值
  value: {
    type: [String, Number, Boolean],
    default: ''
  },
  // 是否禁用整个单选框组
  disabled: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits(['change', 'input']);

const attrs = useAttrs();

const selectedValue = ref(props.value);

const transAttrs = computed(() => {
  return {
    disabled: props.disabled,
    ...attrs
  };
});

const handleChange = (value) => {
  emit('input', value);
  emit('change', value);
};

const listeners = computed(() => {
  return {
    change: handleChange,
    ...attrs
  };
});

const filteredOptions = computed(() => {
  return props.options.filter(item => item !== undefined && item !== null);
});

const labelProp = computed(() => {
  return props.defaultProps?.label || 'label';
});

const valueProp = computed(() => {
  return props.defaultProps?.value || 'value';
});

const disabledProp = computed(() => {
  return props.defaultProps?.disabled || 'disabled';
});

watch(() => props.value, (newVal) => {
  if (newVal !== selectedValue.value) {
    selectedValue.value = newVal;
  }
});

const getItemLabel = (item) => {
  return item[labelProp.value] ?? item.label ?? '';
};
const getItemValue = (item) => {
  return item[valueProp.value] ?? item.value ?? '';
};
const isItemDisabled = (item) => {
  const itemValue = getItemValue(item);
  const isDisabled = item[disabledProp.value] ?? item.disabled ?? false;
  return props.disabledList.includes(itemValue) || isDisabled;
};
const initValue = (value) => {
  selectedValue.value = value !== undefined ? value : '';
  emit('input', selectedValue.value);
};

defineExpose({
  initValue,
});

</script>