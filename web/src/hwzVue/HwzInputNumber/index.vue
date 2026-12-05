<template>
  <div>
    <!-- 千分位显示模式 -->
    <hz-input
      v-if="currency && showCurrency"
      :value-model="formattedCurrency"
      v-bind="currencyAttrs"
      @click="toggleCurrency(false)"
    >
      <template v-if="append" #append></template>
    </hz-input>

    <!-- 数字输入模式 -->
    <hz-input
      v-else
      ref="inputEl"
      v-bind="inputAttrs"
      :value-model="localValue"
      @input="handleInput"
      @blur="handleBlur"
      @focus="handleFocus"
    >
      <template v-if="append" #append>{{ append }}</template>
    </hz-input>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick } from "vue";
import { moneyformat, toNumber } from "@/utils/format";

const props = defineProps({
  value: [Number, String, null], // 输入框绑定值（支持数字、字符串和null）
  append: String, // 输入框后置内容
  maxlength: { // 最大输入长度
    type: Number,
    default: 15
  },
  currency: { // 是否启用千分位显示
    type: Boolean,
    default: false
  },
  max: Number,
  min: {
    type: Number,
    default: 0
  },
  precision: { // 小数位精度（默认2位）
    type: Number,
    default: 2
  },
  disabled: Boolean,
  attrs: {
    type: Object,
    default: () => {}
  }
});

const emit = defineEmits(['input', 'change']);

const inputEl = ref(null);


const localValue = ref(null);
const isCurrencyMode = ref(props.currency); // 当前是否为千分位展示模式

const transAttrs = computed(() => {
  return {
    disabled: props.disabled,
    clearable: true,
    ...props.attrs
  };
});

// 千分位显示模式的输入框属性
const currencyAttrs = computed(() => {
  return {
    ...transAttrs.value,
    readonly: true, // 只读模式
    class: 'currency-display' // 自定义样式类
  };
});
// 数字输入模式的输入框属性
const inputAttrs = computed(() => {
  return {
    ...transAttrs.value,
    maxlength: props.maxlength
  };
});

// 格式化后的千分位显示值
const formattedCurrency = computed(() => {
  return moneyformat(localValue.value, props.precision, '.', ',');
});
// 判断当前值是否有效
const hasValidValue = computed(() => {
  return ![undefined, null, ''].includes(localValue.value);
});
// 是否显示千分位格式
const showCurrency = computed(() => {
  return props.currency && isCurrencyMode.value && hasValidValue.value;
});

const normalizeValue = (val) => {
  if ([null, undefined, ''].includes(val)) {
    return null;
  }
  const num = Number(val);
  return isNaN(num) ? null : num;
};

watch(() => props.value, (val) => {
  if (val !== localValue.value) {
    localValue.value = normalizeValue(val);
  }
}, { immediate: true });

const toggleCurrency = (show) => {
  isCurrencyMode.value = show;
  if (!show) {
    nextTick(() => {
      inputEl.value.focus();
    });
  }
};

const formatNumber = (val) => {
  return toNumber(val, props.precision, props.max, props.min);
};

const emitInput = () => {
  emit('input', localValue.value);
  emit('change', localValue.value);
};

const handleInput = (val) => {
  localValue.value = val;
  emitInput();
};

const handleBlur = () => {
  if ([null, undefined, ''].includes(localValue.value)) {
    emit('input', null);
    return;
  }
  localValue.value = formatNumber(localValue.value);
  isCurrencyMode.value = props.currency;
  emitInput();
};

const handleFocus = () => {
  if (props.currency) {
    isCurrencyMode.value = false;
  }
};

const clear = () => {
  localValue.value = null;
  emitInput();
};
</script>