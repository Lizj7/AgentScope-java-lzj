import { defineComponent, watch } from "vue";

export default defineComponent({
  inheritAttrs: false,
  props: {
    value: {},
    attrs: {
      type: Object,
      default: () => ({}),
    },
    search: Boolean,
    type: {
      //组件名
      type: String,
      required: true,
    },
    span: Number,
    prop: {
      type: String,
      required: true,
    },
    commonParams: {
      type: Object,
      default: () => ({}),
    },
    disabled: Boolean,
    details: Boolean,
  },
  emits: ["update:value"],
  setup(props, ctx) {
    if (!props || !ctx) {
      return { initValue: () => { } };
    }

    const setupResult = {
      type: props?.type,
      disabled: props?.disabled,
      attrs: props?.attrs || {},
      details: props?.details,
      emit: ctx?.emit,
      modelValue: props?.value,
    };

    const initValue = (value) => {
      if (ctx.emit) {
        ctx.emit("update:value", value);
      }
    };

    watch(
      () => props.value,
      (newVal) => {
        if (ctx.emit) {
          ctx.emit("update:value", newVal);
        }
      },
      { immediate: true },
    );

    return {
      ...setupResult,
      initValue,
    };
  },
});