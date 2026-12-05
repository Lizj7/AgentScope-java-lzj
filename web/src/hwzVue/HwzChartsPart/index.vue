<template>
  <div
    v-if="loading"
    v-loading="loading"
    :style="{ width: chartWidth + '%', height: InitHeight }"
  />
  <hwz-simple-charts
    v-else
    :title="(showTitle === '1' ? graphName : ' ') || title"
    :data="obj"
    :width="chartWidth"
    :height="height"
    :params="params"
    :loading="loading"
    :other="conclusion"
    :need-full-screen="false"
    @changePie="changePie"
  />
</template>

<script setup>
import { commonChart } from "@/apis/common";
import { ref, computed, watch } from "vue";
defineOptions({
  name: "HwzChartsPart",
});
const emit = defineEmits(["changePie"]);
const props = defineProps({
  height: [String, Number],
  radius: Array,
  params: Object,
  title: String,
});

// 定义响应式变量
const showTitle = ref("0");
const graphName = ref("");
const graphData = ref({});
const obj = ref(null);
const loading = ref(true);
const chartWidth = ref(100);
const conclusion = ref("");

// 计算属性
const InitHeight = computed(() => {
  if (typeof props.height === "number") {
    return props.height + "px";
  }
  return props.height;
});

// 方法定义
const initChart = ({
  graphName: name,
  option,
  showTitle: title,
  conclusion: conc,
}) => {
  showTitle.value = title;
  graphName.value = name;
  conclusion.value = conc;

  try {
    obj.value = option ? JSON.parse(option) : {};
  } catch (e) {
    console.error("图表选项解析错误:", e);
    obj.value = {};
  }
};

const getChart = () => {
  loading.value = true;
  obj.value = null;
  commonChart(props.params)
    .then((res) => {
      graphData.value = res;
      initChart(res);
    })
    .catch(() => {
      graphData.value = {};
    })
    .finally(() => {
      loading.value = false;
    });
};

const initParams = ({ graphId }) => {
  if (!["", null, undefined].includes(graphId)) {
    getChart();
  }
};

const changePie = (id) => {
  emit("changePie", id);
};

// 添加对params的watch
watch(() => props.params, initParams, { immediate: true, deep: true });
</script>

<style scoped lang="scss">
iframe {
  overflow-x: hidden;
  overflow-y: auto;
  border: 0 none;
}
</style>
