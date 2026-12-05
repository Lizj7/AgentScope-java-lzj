<template>
  <hz-checkbox-group v-model="visible" v-bind="transAttrs" v-on="listeners">
    <hz-checkbox
      v-for="(item, index) in filteredOptions"
      :key="item[valueProp] || item.value || index"
      :disabled="isItemDisabled(item)"
      :label="getItemValue(item)"
    >
      {{ getItemLabel(item) }}
    </hz-checkbox>
  </hz-checkbox-group>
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
    type: Array,
    default: () => []
  },
  // 是否禁用整个复选框组
  disabled: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits(['input', 'change']);

const visible = ref(props.value || []);
const attrs = useAttrs();

const transAttrs = computed(() => {
  return {
    ...attrs, // 合并从父组件传入的所有属性和事件
    disabled: props.disabled
  };
});

const handleChange = (value) => {
  emit('input', value);
  emit('change', value);
};

const listeners = computed(() => {
  return {
    ...attrs, // 合并从父组件传入的所有属性和事件
    change: handleChange
  };
});

const filteredOptions = computed(() => {
  return props.options.filter((item) => item !== undefined && item !== null);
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
  if (JSON.stringify(newVal) !== JSON.stringify(visible.value)) {
    visible.value = newVal;
  }
}, { deep: true });

const getItemLabel = (item) => {
  return item[labelProp.value] ?? item.label ?? '';
};

const getItemValue = (item) => {
  return item[valueProp.value] ?? item.value ?? '';
};

const isItemDisabled = (item) => {
  const itemValue = getItemValue(item);
  return props.disabledList.includes(itemValue) ||
      (item[disabledProp.value] ?? item.disabled ?? false);
};
// 初始化
const initValue = (value) => {
  visible.value = Array.isArray(value) ? [...value] : [];
  emit('input', visible.value);
};
defineExpose({
  initValue,
});

</script>
