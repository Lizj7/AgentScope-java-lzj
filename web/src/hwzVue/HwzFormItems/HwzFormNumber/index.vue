<template>
    <hz-input-number v-model="visible" style="width: 100%" class="hwz-input-number" v-bind="transAttrs"
        v-on="listeners" />
</template>

<script setup>
import { ref, computed, watch, useAttrs } from "vue";
import HzFormMixins from "../HzFormMixins";

defineOptions({
    name: "HwzFormNumber",
});
const props = defineProps({});
const emit = defineEmits(["update:modelValue", "input"]); // 保持向后兼容

const {
    // commonParams,
    disabled: mixinDisabled,
    attrs: mixinAttrs,
    $listeners: mixinListeners,
} = HzFormMixins.setup();

const visible = ref(undefined);

const transAttrs = computed(() => {
    return {
        disabled: Boolean(mixinDisabled?.value),
        controls: false,
        precision: 2,
        placeholder: "请输入",
        ...(mixinAttrs?.value || {}),
    };
});
watch(
    () => props.modelValue,
    (newVal) => {
        // 确保传入的值是数字类型、undefined或null
        if (
            typeof newVal === "number" ||
            newVal === null ||
            newVal === undefined
        ) {
            visible.value = newVal;
        } else if (typeof newVal === "object") {
            // 如果是对象，尝试提取数值
            const numVal = Number(Object.values(newVal)[0]);
            visible.value = isNaN(numVal) ? undefined : numVal;
        } else {
            // 其他类型尝试转换
            visible.value = Number(newVal) || undefined;
        }
    },
    { immediate: true }
);

watch(visible, (newVal) => {
    // 确保只emit数字类型或undefined/null
    const emitValue = typeof newVal === "number" ? newVal : undefined;
    emit("update:modelValue", emitValue);
    emit("input", emitValue); // 兼容旧代码
});

const listeners = computed(() => Object.assign({}, mixinListeners?.value));

// ========== 方法 ==========
function initValue(v) {
    visible.value = v;
    emit("input", visible.value);
}

defineExpose({
    initValue,
});
</script>

<style scoped></style>
