<template>
  <div
    id="main"
    ref="simpleChart"
    v-loading="loading"
    :style="{ height: InitHeight, width: width + '%' }"
    :class="className"
    class="hwz-simple-charts"
  >
    <!-- <div v-if="loading"
             class="f-14 f-wb">
            {{InitTitle}}
        </div>-->
    <iframe
      v-if="data && data.dataUrl"
      allowfullscreen="allowfullscreen"
      :src="data && data.dataUrl"
      width="100%"
      height="100%"
    />
    <div ref="charts" class="w100 h100" />
    <slot>
      <div v-if="other" class="other-notice">
        {{ typeof other === "string" ? other : "" }}
      </div>
    </slot>
    <div
      v-if="(!data || !data.dataUrl) && !show"
      class="w100 p-abs hz-charts-empty f-14 f-wb"
    >
      {{ InitTitle }}
    </div>
    <hz-button
      v-if="isClose"
      class="hz-simple-chart-close"
      type="primary"
      link
      @click="close"
    >
      <img :src="closeIcon" />
    </hz-button>
  </div>
</template>

<script setup>
import {
  computed,
  ref,
  watch,
  inject,
  onMounted,
  onBeforeUnmount,
  onActivated,
  onDeactivated,
} from "vue";
import {
  addResizeListener,
  removeResizeListener,
} from "@/utils/resize-event.js";
import { fullScreen, exitScreen } from "@/utils/screen";
import debounce from "lodash/debounce";
import { off } from "@/utils/dom";
import picPreviewClose from "@/assets/svg/pic_preview_close.svg";

defineOptions({
  name: "HwzSimpleCharts",
});
const props = defineProps({
  className: String,
  //数据
  data: {
    type: Object,
    default: () => ({}),
  },
  other: {
    type: [Object, String],
  },
  title: {
    type: String,
    default: "",
  },
  width: {
    type: Number,
    default: 100,
  },
  height: {
    type: [String, Number],
    default: 240,
  },
  loading: {
    //是否loading
    type: Boolean,
    default: true,
  },
  watcher: {
    //是否监听变化
    type: Boolean,
    default: true,
  },
  needFullScreen: {
    //是否需要全屏
    type: Boolean,
    default: true,
  },
  params: Object,
});

// emit
const emit = defineEmits(["handleChartClick"]);

// data refs
const charts = ref(null);
const chart = ref(null);
const show = ref(false);
const isClose = ref(false);
const onClose = ref(null);
const closeIcon = ref(picPreviewClose);
const optionCopy = ref(null);
const resizeWidth = ref(0);
const isShow = ref(true);
const refresh = ref(false);

// 导入echarts
const echarts = inject("$echarts");
const InitHeight = computed(() => {
  if (typeof props.height === "number") {
    return props.height + "px";
  }
  return props.height;
});
const InitTitle = computed(() => {
  return props.title || (props.data?.title ? props.data.title.text : "");
});
function isOver() {
  if (chart.value) {
    chart.value.on("click", (params) => {
      emit("handleChartClick", params, optionCopy.value);
    });
  }
}

function resize() {
  if (props.data && chart.value && props.watcher && show.value) {
    chart.value.resize();
    const option = optionCopy.value;
    chart.value.clear();
    chart.value.setOption(option, {
      notMerge: true,
    });
  }
}

function initChart() {
  const option = props.data;
  optionCopy.value = option;
  if (!props.data) {
    return;
  }
  if (props.data.dataUrl) {
    return;
  }
  const list = option.series || [];
  list.forEach((item) => {
    if (item.data && item.data.length) {
      show.value = true;
    }
  });
  if (!show.value) {
    chart.value && chart.value.clear();
    return;
  }
  chart.value = echarts.init(charts.value);
  isOver();
  removeResizeListener(charts.value);
  addResizeListener(
    charts.value,
    debounce(() => {
      const rect = charts.value && charts.value.getBoundingClientRect();
      if (rect && rect.width && rect.width !== resizeWidth.value) {
        resizeWidth.value = rect.width;
        resize();
      }
    }, 200),
  );
}

function close() {
  onClose.value();
  exitScreen();
}

// 监听props变化
watch(
  () => props.data,
  () => {
    if (isShow.value) {
      initChart();
      resize();
    } else {
      refresh.value = true;
    }
  },
  { deep: true },
);

watch(
  () => isClose.value,
  (v) => {
    if (v) {
      fullScreen();
    }
  },
  { immediate: true },
);

// lifecycle hooks
onMounted(() => {
  initChart();
});

onBeforeUnmount(() => {
  if (chart.value) {
    chart.value.dispose();
    chart.value = null;
  }
  removeResizeListener(charts.value);
  off(charts.value, "mouseleave");
  off(charts.value, "mouseenter");
});

onActivated(() => {
  isShow.value = true;
  if (refresh.value) {
    refresh.value = false;
    initChart();
    resize();
  }
});

onDeactivated(() => {
  isShow.value = false;
});

defineExpose({
  name: "HwzSimpleCharts",
  close,
  resize,
  initChart,
});
</script>

<style scoped lang="scss">
.flex {
  @mixin flex {
    display: flex;
  }
  @mixin wrap {
    @include flex;
    flex-direction: row;
    justify-content: space-between;
    align-items: center;
  }
  @include flex;
  &-c {
    @include flex;
    justify-content: center;
    align-items: center;
  }
  &-nowrap {
    @include wrap;
    flex-wrap: nowrap;
  }
  &-wrap {
    @include wrap;
    flex-wrap: wrap;
  }
}
@mixin fix {
  &:before,
  &:after {
    content: "";
    display: table;
  }

  &:after {
    clear: both;
  }
}
.hwz-simple-charts {
  @include fix;
  position: relative;
}
.hz-charts-empty {
  height: 100%;
  top: 0;
  left: 0;
  z-index: 1;
  background: url("../../assets/svg/no-date.svg") center center no-repeat;
  background-color: rgba(255, 255, 255);
  background-size: 25%;
}
.hz-data-zoom-base {
  width: 100%;
  height: 100%;
  min-width: 600px;
  min-height: 260px;
  background: #ffffff;
  position: fixed !important;
  top: 0;
  left: 0;
  padding: 16px;
}
.hz-simple-chart-close {
  position: absolute;
  top: 8px;
  right: 8px;
}
::v-deep .other-notice {
  color: #445c86;
  font-size: 13px;
  .fix {
    &:before,
    &:after {
      content: "";
      display: table;
    }

    &:after {
      clear: both;
    }
  }
  & > div {
    span {
      color: #000038;
      font-weight: bold;
      padding-left: 14px;
    }
    font-weight: bold;
    color: #000;
    line-height: 20px;
    & + div {
      margin: 12px 0;
    }
  }
}
</style>
