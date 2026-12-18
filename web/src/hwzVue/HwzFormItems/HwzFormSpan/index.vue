<template>
  <div class="hwz-form-span-item">
    <hwz-render-slot v-if="render" :row="scope" :render="render" />
    <template v-else-if="formatter">
      {{ formatter(scope) }}
    </template>
    <div v-else :title="showTitle ? elForm.model[prop] : ''">
      {{ currency ? toCurrency(elForm.model[prop]) : elForm.model[prop] }}
      {{ [null, "", undefined].includes(elForm.model[prop]) ? "" : append }}
    </div>
  </div>
</template>

<script setup>
import { computed, inject } from "vue";
import HzFormMixins from "../HzFormMixins";
import { toCurrency } from "@/utils/format";
defineOptions({
  name: "HwzFormSpan",
});
const elForm = inject("elForm");
const { disabled, attrs, $listeners, prop } = HzFormMixins.setup();

const props = defineProps({
  render: Function,
  formatter: Function,
  // 是否鼠标滑过显示
  showTitle: {
    type: Boolean,
    default: true,
  },
  currency: {
    type: Boolean,
    default: false,
  },
  append: String,
});

const scope = computed(() => ({
  row: elForm.model,
}));

const transAttrs = computed(() => ({
  disabled: Boolean(disabled.value),
  ...attrs.value,
}));

const listeners = computed(() => Object.assign({}, $listeners.value));
</script>

<style scoped lang="scss">
.hwz-form-span-item {
  line-height: 20px;
}
</style>
