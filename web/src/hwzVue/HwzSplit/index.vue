<template>
  <div ref="outerWrapper" :class="wrapperClasses">
    <div v-if="isHorizontal" :class="`${prefix}-horizontal`">
      <div
        :style="{ right: `${anotherOffset}%` }"
        class="left-pane"
        :class="paneClasses"
      >
        <slot name="left" />
      </div>
      <div
        :class="`${prefix}-trigger`"
        :style="{ left: `${offset}%` }"
        @mousedown="handleMousedown"
      >
        <slot name="trigger" />
      </div>
      <div
        :style="{ left: `${offset}%` }"
        class="right-pane"
        :class="paneClasses"
      >
        <slot name="right" />
      </div>
    </div>
    <div v-else :class="`${prefix}-vertical`">
      <div
        :style="{ bottom: `${anotherOffset}%` }"
        class="top-pane"
        :class="paneClasses"
      >
        <slot name="top" />
      </div>
      <div
        :class="`${prefix}-trigger`"
        :style="{ top: `${offset}%` }"
        @mousedown="handleMousedown"
      >
        <slot name="trigger" />
      </div>
      <div
        :style="{ top: `${offset}%` }"
        class="bottom-pane"
        :class="paneClasses"
      >
        <slot name="bottom" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from "vue";
import { on, off } from "@/utils/dom";
defineOptions({
  name: "HwzSplit",
});
const props = defineProps({
  value: {
    type: [Number, String],
    default: 0.5,
  },
  mode: {
    validator(value) {
      return ["horizontal", "vertical"].includes(value);
    },
    default: "horizontal",
  },
  min: {
    type: [Number, String],
    default: "40px",
  },
  max: {
    type: [Number, String],
    default: "40px",
  },
});

const emit = defineEmits([
  "input",
  "on-moving",
  "on-move-end",
  "on-move-start",
]);

const outerWrapper = ref(null);
const prefix = "hz-split";
const offset = ref(0);
const oldOffset = ref(0);
const isMoving = ref(false);
const initOffset = ref(0);

const wrapperClasses = computed(() => {
  return [`${prefix}-wrapper`, isMoving.value ? "no-select" : ""];
});

const paneClasses = computed(() => {
  return [
    `${prefix}-pane`,
    {
      [`${prefix}-pane-moving`]: isMoving.value,
    },
  ];
});

const isHorizontal = computed(() => {
  return props.mode === "horizontal";
});

const anotherOffset = computed(() => {
  return 100 - offset.value;
});

const valueIsPx = computed(() => {
  return typeof props.value === "string";
});

const offsetSize = computed(() => {
  return isHorizontal.value ? "offsetWidth" : "offsetHeight";
});

function px2percent(numerator, denominator) {
  return parseFloat(numerator) / parseFloat(denominator);
}

function getComputedThresholdValue(type) {
  const size = outerWrapper.value[offsetSize.value];
  if (valueIsPx.value) {
    return typeof props[type] === "string" ? props[type] : size * props[type];
  }
  return typeof props[type] === "string"
    ? px2percent(props[type], size)
    : props[type];
}

function getMax(value1, value2) {
  if (valueIsPx.value) {
    return `${Math.max(parseFloat(value1), parseFloat(value2))}px`;
  }
  return Math.max(value1, value2);
}

const computedMin = computed(() => {
  return getComputedThresholdValue("min");
});

const computedMax = computed(() => {
  return getComputedThresholdValue("max");
});

function getAnotherOffset(value) {
  let res = 0;
  if (valueIsPx.value) {
    res = `${outerWrapper.value[offsetSize.value] - parseFloat(value)}px`;
  } else {
    res = 1 - value;
  }
  return res;
}

function computeOffset() {
  const baseValue = valueIsPx.value
    ? px2percent(props.value, outerWrapper.value[offsetSize.value])
    : props.value;
  offset.value = (baseValue * 10000) / 100;
}

function handleMove(e) {
  const pageOffset = isHorizontal.value ? e.pageX : e.pageY;
  const deltaOffset = pageOffset - initOffset.value;
  const outerWidth = outerWrapper.value[offsetSize.value];
  let value = valueIsPx.value
    ? `${parseFloat(oldOffset.value) + deltaOffset}px`
    : px2percent(outerWidth * oldOffset.value + deltaOffset, outerWidth);
  const anotherValue = getAnotherOffset(value);
  if (parseFloat(value) <= parseFloat(computedMin.value)) {
    value = getMax(value, computedMin.value);
  }
  if (parseFloat(anotherValue) <= parseFloat(computedMax.value)) {
    value = getAnotherOffset(getMax(anotherValue, computedMax.value));
  }
  e.atMin = props.value === computedMin.value;
  e.atMax = valueIsPx.value
    ? getAnotherOffset(props.value) === computedMax.value
    : getAnotherOffset(props.value).toFixed(5) === computedMax.value.toFixed(5);
  emit("input", value);
  emit("on-moving", e);
}

function handleUp() {
  isMoving.value = false;
  off(document, "mousemove", handleMove);
  off(document, "mouseup", handleUp);
  emit("on-move-end");
}

function handleMousedown(e) {
  initOffset.value = isHorizontal.value ? e.pageX : e.pageY;
  oldOffset.value = props.value;
  isMoving.value = true;
  on(document, "mousemove", handleMove);
  on(document, "mouseup", handleUp);
  emit("on-move-start");
}

watch(
  () => props.value,
  () => {
    computeOffset();
  },
);

onMounted(() => {
  computeOffset();
  window.addEventListener("resize", computeOffset);
});
</script>
<style scoped lang="scss">
.hz-split {
  &-wrapper {
    width: 100%;
    height: 100%;
    border-radius: 4px;
  }
  &-horizontal {
    position: relative;
    height: 100%;
    .left-pane {
      left: 0;
      padding: 4px 10px;
    }
    .right-pane {
      right: 0;
      padding: 4px 10px;
    }
    & > div {
      overflow: auto;
      border: 1px solid #f5f2f0;
      position: absolute;
      top: 0;
      bottom: 0;
    }
    .hz-split-trigger {
      z-index: 1;
      width: 8px;
      background: #c3c3c3;
      cursor: pointer;
      height: 60px;
      border-radius: 4px;
      position: relative;
      top: calc(50% - 30px);
      margin-left: -4px;
    }
  }
  &-vertical {
    position: relative;
    height: 100%;
    .top-pane {
      top: 0;
      padding: 10px 4px;
    }
    .bottom-pane {
      bottom: 0;
      padding: 10px 4px;
    }
    & > div {
      overflow: auto;
      border: 1px solid #f5f2f0;
      position: absolute;
      left: 0;
      right: 0;
    }
    .hz-split-trigger {
      z-index: 1;
      height: 8px;
      background: #c3c3c3;
      cursor: pointer;
      border-radius: 4px;
    }
  }
}
</style>
