<template>
    <hz-radio-group v-model="visible" v-bind="transAttrs" v-on="listeners">
        <hz-radio v-for="(v, i) in options || commonParams[selectKey]" :key="i" :disabled="
        disabledList.includes(
          v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value,
        )
      " :value="
        v[defaultProps.value] !== undefined ? v[defaultProps.value] : v.value
      ">
            {{ v[defaultProps.label] || v.label }}
        </hz-radio>
    </hz-radio-group>
</template>

<script setup>
import { ref, computed } from "vue";
import HzFormMixins from "../HzFormMixins";
defineOptions({
    name: "HwzFormRadio",
});
const {
    // commonParams,
    disabled: mixinDisabled,
    attrs: mixinAttrs,
    $listeners: mixinListeners,
} = HzFormMixins.setup();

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
    commonParams: {
        type: Object,
        default: () => ({}),
    },
    options: {
        type: Array,
    },
});

const emit = defineEmits(["input"]);
const visible = ref(undefined);

const transAttrs = computed(() => ({
    disabled: Boolean(mixinDisabled?.value),
    ...(mixinAttrs?.value || {}),
}));

const listeners = computed(() => Object.assign({}, mixinListeners?.value));

function initValue(v) {
    visible.value = v !== undefined ? v : "";
    emit("input", visible?.value);
}

defineExpose({
    initValue,
});
</script>

<style scoped></style>
