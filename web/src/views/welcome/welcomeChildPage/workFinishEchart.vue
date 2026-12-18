<template>
  <div class="work-finish-echart">
    <el-card class="box-card">
      <template #header>
        <div class="clearfix">
          <span>工作统计完成情况</span>
          <a href="javascript:void(0)">近30天</a>
        </div>
      </template>
      <div class="echart-wrap">
        <div class="todo-list">
          <!-- echart图表 -->
          <commonPie :value="datacc" :color="commonColor" unit="个"></commonPie>
        </div>
      </div>
    </el-card>
  </div>
</template>
<script setup>
import { ref } from "vue";
import commonPie from "./commonPie.vue";

const datacc = ref([
  {
    name: "高风险问题",
    value: "3",
    per: "13%",
  },
  {
    name: "中风险问题",
    value: "4",
    per: "20%",
  },
  {
    name: "低风险问题",
    value: "13",
    per: "65%",
  },
  {
    name: "低风险问题",
    value: "13",
    per: "65%",
  },
  {
    name: "低风险问题",
    value: "13",
    per: "65%",
  },
]);

const commonColor = ref([
  { c1: "#5441EF", c2: "#467EFF" },
  { c1: "#7BF3D5", c2: "#1890FF" },
  { c1: "#FEEA4E", c2: "#FFC046" },
  { c1: "#39C7EB", c2: "#EE94D8" },
  { c1: "#E764B6", c2: "#EE9494" },
]);
</script>
<style scoped>
.work-finish-echart {
  margin-top: 1rem;
}
.work-finish-echart .el-card__header a {
  font-size: 1.3rem;
  color: #2a7aff;
  text-align: left;
  float: right;
  text-decoration: none;
}
.work-finish-echart .el-card__header a.stateColor {
  color: #2a7aff;
}
.echart-pie {
  width: 18rem;
  height: 18rem;
  margin: 3.2rem auto 4rem;
}
.echart-desc {
  display: flex;
  justify-content: space-between;
  padding: 0 1.7rem 1.6rem 1.8rem;
}
.echart-desc > ul {
  flex: 1;
}
.echart-desc > ul:first-of-type {
  margin-right: 4rem;
}
.echart-desc > ul li {
  display: flex;
  justify-content: space-between;
}
.echart-desc > ul li:not(:first-of-type) {
  margin-top: 1.2rem;
}
.echart-desc > ul li > div > i {
  display: inline-block;
  width: 0.8rem;
  height: 0.8rem;
  border-radius: 50%;
  background: #1455c0;
  margin-right: 0.8rem;
}
.echart-desc > ul li > div > span {
  font-size: 1.3rem;
  color: #445c86;
  text-align: left;
  line-height: 2rem;
}
.echart-desc > ul li > span:first-of-type {
  display: inline-block;
  font-size: 1.3rem;
  color: #8799aa;
  text-align: left;
  line-height: 2rem;
}
.echart-desc > ul li > span:last-of-type {
  font-size: 1.3rem;
  color: #445c86;
  text-align: left;
  line-height: 2rem;
}
.hzicon-font {
  display: inline-block;
  font-size: 1.6rem !important;
}
</style>
