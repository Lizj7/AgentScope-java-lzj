<template>
  <div class="common-pie-chats-box clearfix">
    <div ref="dom" class="charts chart-common-pie"></div>
    <div class="pie-charts-legend clearfix">
      <div v-for="(item, i) in value" :key="i" class="legend-item">
        <div
          class="item-dot"
          :style="{
            background:
              'linear-gradient(128deg,' +
              color[i].c1 +
              ' 0%,' +
              color[i].c2 +
              ' 100%)',
          }"
        ></div>
        <div class="item-name" :title="item.name">{{ item.name }}</div>
        <div class="item-per" :title="item.per">| {{ item.per }}</div>
        <div class="item-value" :title="item.value">
          {{ item.value }}{{ unit }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, defineProps, toRefs } from "vue";
import echarts from "echarts";

const props = defineProps({
  value: Array,
  color: Array,
  chartName: String,
  text: String,
  unit: String,
});

const { value, color } = toRefs(props);
const dom = ref(null);

const drawLine = () => {
  if (!dom.value) {
    return;
  }

  const myChart = echarts.init(dom.value);
  let option = {};

  option.tooltip = {
    trigger: "item",
    backgroundColor: "rgba(255,255,255,0)",
    formatter: function (params) {
      for (let i = 0; i < value.value.length; i++) {
        if (value.value[i].name === params.name) {
          return (
            '<div class="charts-tooltips"><i class="iconDot" style="background:' +
            color.value[params.dataIndex].c1 +
            '"></i>' +
            value.value[i].name +
            ": " +
            value.value[i].per +
            "</div>"
          );
        }
      }
    },
  };

  option.series = [
    {
      name: "完成情况",
      type: "pie",
      avoidLabelOverlap: false,
      label: {
        show: false,
        position: "center",
      },
      labelLine: {
        show: false,
      },
      data: value.value,
      itemStyle: {
        color: function (params) {
          return new echarts.graphic.LinearGradient(1, 0, 0, 0, [
            {
              offset: 0,
              color: color.value[params.dataIndex].c1,
            },
            {
              offset: 1,
              color: color.value[params.dataIndex].c2,
            },
          ]);
        },
      },
    },
  ];

  myChart.setOption(option);
};

onMounted(() => {
  drawLine();
});
</script>

<style>
.common-pie-chats-box {
  width: 100%;
}
.chart-common-pie {
  width: 50%;
  height: 20rem;
  float: left;
}
.common-pie-chats-box .pie-charts-legend {
  width: 50%;
  float: left;
}
.common-pie-chats-box .legend-item {
  width: 38%;
  height: 2rem;
  margin: 0 6% 1.2rem;
  float: left;
}
.common-pie-chats-box .legend-item > .item-dot {
  width: 0.8rem;
  height: 0.8rem;
  background: #1b91e2;
  border-radius: 0.4rem;
  margin-right: 0.8rem;
  margin-top: 0.6rem;
  float: left;
}
.common-pie-chats-box .legend-item > .item-name {
  font-family: Helvetica;
  font-size: 1.3rem;
  color: #445c86;
  text-align: left;
  line-height: 2rem;
  float: left;
  margin-right: 0.8rem;
  width: calc(100% - 9rem);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.common-pie-chats-box .legend-item > .item-per {
  font-family: SourceHanSansCN-Normal;
  font-size: 1.3rem;
  color: #8799aa;
  text-align: left;
  line-height: 2rem;
  float: left;
}
.common-pie-chats-box .legend-item > .item-value {
  font-family: Helvetica;
  font-size: 1.3rem;
  color: #445c86;
  text-align: right;
  line-height: 2rem;
  float: right;
  width: 3rem;
}
.charts-tooltips {
  padding: 0.8rem;
  background: rgba(255, 255, 255, 0.9);
  box-shadow: 0 2px 4px 0 rgba(31, 43, 68, 0.15);
  border-radius: 0.2rem;
  font-family: SourceHanSansCN-Regular;
  font-size: 1.2rem;
  color: #445c86;
  text-align: left;
  line-height: 1.8rem;
}
.charts-tooltips > .iconDot {
  display: inline-block;
  width: 0.5rem;
  height: 0.5rem;
  border-radius: 100%;
  vertical-align: center;
  margin-right: 0.4rem;
}
</style>
