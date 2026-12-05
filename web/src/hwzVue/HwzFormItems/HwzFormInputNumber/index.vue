<template>
    <div>
        <hz-input v-show="currency && showCurrency" v-model="visibleCurrency" v-bind="transAttrs" @clear="onClear"
            @focus="changeCurrency">
            <template v-if="append" #append>
                {{ append }}
            </template>
        </hz-input>
        <hz-input v-show="!showCurrency || !currency" ref="inputnumber" v-model="visible" :maxlength="maxlength"
            v-bind="transAttrs" @clear="onClear" @blur="onInputNumberBlur(max, min, precision)" v-on="listeners">
            <template v-if="append" #append>
                {{ append }}
            </template>
        </hz-input>
    </div>
</template>

<script setup>
import { ref, computed, nextTick } from "vue";
import HzFormMixins from "../HzFormMixins";
import { moneyformat, toNumber } from "@/utils/format";
defineOptions({
    name: "HwzFormInputNumber",
});
// ========== 工具函数 ==========
const isValueExist = (value) => {
    return value !== undefined && value !== null && value !== "";
};
const {
    // commonParams,
    disabled: mixinDisabled,
    attrs: mixinAttrs,
    $listeners: mixinListeners,
} = HzFormMixins.setup();

// ========== Props & Emits ==========
const props = defineProps({
    append: String,
    maxlength: {
        type: Number,
        default: 15,
    },
    currency: Boolean,
    max: Number,
    min: Number,
    precision: Number,
    disabled: Boolean,
    attrs: {
        type: Object,
        default: () => ({}),
    },
});

const emit = defineEmits(["input"]);

// ========== 响应式状态 ==========
const visible = ref(undefined);
const showCurrency = ref(props.currency || false);
const inputnumber = ref(null);

const transAttrs = computed(() => ({
    disabled: Boolean(mixinDisabled?.value),
    ...(mixinAttrs?.value || {}),
}));

const listeners = computed(() => Object.assign({}, mixinListeners?.value));

const visibleCurrency = computed(() =>
    moneyformat(visible.value, props.precision, ".", ",")
);

// ========== 方法 ==========
function initValue(v) {
    visible.value = v;
    emit("input", visible.value);
}

defineExpose({
    initValue,
});

function onInputNumber(v) {
    console.log(v);
    visible.value = v;
    emit("input", visible.value);
}

function onInputNumberBlur(max, min = 0, precision = 2) {
    showCurrency.value = !showCurrency.value;
    if ("clearValue" in props.attrs && !isValueExist(visible.value)) {
        emit("input", null);
    } else {
        visible.value = toNumber(visible.value, precision, max, min);
        emit("input", visible.value);
    }
}

function changeCurrency() {
    showCurrency.value = !showCurrency.value;
    nextTick(() => {
        inputnumber.value.focus();
    });
}

function onClear() {
    visible.value = undefined;
    emit("input", undefined);
}

// ========== 响应式状态 ==========
// const mixinState = HzFormMixins({
//     props,
//     emit,
// });

// 合并方法
// const mergedMethods = {
//     ...mixinState,
//     initValue,
//     onInputNumber,
//     onInputNumberBlur,
//     changeCurrency,
//     onClear,
// };
</script>

<style scoped lang="scss">
.el-input {
    &-group {
        &.is-disabled {
            vertical-align: top;
        }
        ::v-deep .el-input-group__append {
            height: 32px;
            line-height: 100%;
            min-width: unset;
            width: auto;
        }
    }
}
</style>
