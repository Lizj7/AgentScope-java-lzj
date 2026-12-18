<template>
  <hz-date-picker
    v-model="visible"
    style="width: 100%"
    v-bind="transAttrs"
    :type="type"
    v-on="listeners"
  />
</template>

<script setup>
import { ref, computed, watch } from "vue";
import HzFormMixins from "../HzFormMixins";
defineOptions({
  name: "HwzFormDate",
});
const props = defineProps({});
const emit = defineEmits(["input"]);

const visible = ref("");
const dataFormat = {
  date: "yyyy-MM-dd",
  datetime: "yyyy-MM-dd HH:mm:ss",
  month: "yyyy-MM",
  year: "yyyy",
  daterange: "yyyy-MM-dd",
  datetimerange: "yyyy-MM-dd HH:mm:ss",
  monthrange: "yyyy-MM",
};

const { type, disabled, attrs, $listeners } = HzFormMixins.setup();

const isRange = computed(() => {
  if (["date", "datetime", "month", "year"].includes(type)) {
    return false;
  } else if (["daterange", "datetimerange", "monthrange"].includes(type)) {
    return true;
  }
  return false;
});

const transAttrs = computed(() => {
  let obj = {};
  if (!isRange.value) {
    obj = {
      placeholder: "请选择",
      align: "right",
    };
  } else {
    obj = {
      startPlaceholder: "开始日期",
      endPlaceholder: "结束日期",
      align: "right",
      rangeSeparator: "~ ",
    };
  }
  let format = dataFormat[type];
  return {
    disabled: Boolean(disabled),
    clearable: true,
    unlinkPanels: true,
    format,
    valueFormat: format,
    ...obj,
    ...attrs,
  };
});

const listeners = computed(() => Object.assign({}, $listeners));

const initValue = (v) => {
  visible.value = v || "";
  emit("input", visible.value);
};

defineExpose({
  initValue,
});
</script>

<style scoped></style>
