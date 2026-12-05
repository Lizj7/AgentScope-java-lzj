<template>
  <hz-input-number
    style="width: 100%;"
    class="hwz-input-number"
    v-bind="transAttrs"
    :model-value="visible"
    v-on="listeners"
    @input="handleInput">
  </hz-input-number>
</template>

<script setup>
import { ref, onBeforeMount, computed, watch } from 'vue';

const props = defineProps({
  value: {
    type: [Number, String, null], // 明确支持null类型
    default: null
  },
  disabled: {
    type: Boolean,
    default: false
  },
  precision: {
    type: [Number, null],
    default: null,
    validator: val => val === null || Number.isInteger(val) && val >= 0
  },
  attrs: {
    type: Object,
    default: () => ({})
  }
});

const emit = defineEmits(['change']);

const visible = ref(null);

const transAttrs = computed(() => {
  return {
    ...props.atrrs,
    disabled: props.disabled,
    controls: false,
    precision: props.precision,
    placeholder: '请输入'
  }
});


const formatValue = (val) => {
  if ([null, '', undefined].includes(val)) {
    return null;
  }
  if (props.precision === null) {
    return Number(val);
  }
  return parseFloat(Number(val).toFixed(props.precision));
};

const handleInput = (val) => {
  const formatted = formatValue(val);
  visible.value = formatted;
  emit('input', formatted);
};

const clear = () => {
  visible.value = null;
  emit('input', null);
};

const listeners = computed(() => {
  return {
    ...props.attrs,
    change: (val) => {
      emit('change', formatValue(val));
    }
  }
});

watch(() => props.value, val => {
  visible.value = formatValue(val);
}, { immediate: true });


onBeforeMount(() => {
  // 组件创建时显示设置初始值
  visible.value = props.value !== undefined ? props.value : null;
});

</script>