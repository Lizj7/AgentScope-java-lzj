<template>
  <hz-date-picker
    v-model="visible"
    style="width: 100%;"
    v-bind="transAttrs"
    :type="type"
    v-on="listeners"
  >
  </hz-date-picker>
</template>

<script setup>
import { ref, computed, useAttrs } from 'vue';

const props = defineProps({
  type: {
    type: String,
    default: 'date'
  },
  disabled: {
    type: Boolean,
    default: false
  }
});
const emit = defineEmits(['input']);
const attrs = useAttrs();

const visible = ref('');
const dataFormat = {
  date: 'YYYY-MM-DD',
  datetime: 'YYYY-MM-DD HH:mm:ss',
  month: 'YYYY-MM',
  year: 'YYYY',
  daterange: 'YYYY-MM-DD',
  datetimerange: 'YYYY-MM-DD HH:mm:ss',
  monthrange: 'YYYY-MM'
};

const isRange = computed(() => {
  if (['date','datetime','month','year'].includes(props.type)) {
    return false;
  } else if (['daterange','datetimerange','monthrange'].includes(props.type)) {
    return true;
  }
  return false;
});

const transAttrs = computed(() => {
  let obj = {};
  if (!isRange.value) {
    obj = {
      placeholder: '请选择',
      align: 'right'
    };
  } else {
    obj = {
      startPlaceholder: '开始日期',
      endPlaceholder: '结束日期',
      align: 'right',
      rangeSeparator: '~ '
    };
  }
  let format = dataFormat[props.type];
  return {
    disabled: Boolean(props.disabled),
    clearable: true,
    unlinkPanels: true,
    format,
    valueFormat: format,
    ...obj,
    ...attrs
  };
});

const listeners = computed(() => {
  return Object.assign({}, attrs);
});

const initValue = (v) => {
  visible.value = v || '';
  emit('input', visible.value);
};

defineExpose({
  initValue,
});

</script>