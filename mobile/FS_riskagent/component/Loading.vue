<template>
  <div class="loading-container" v-if="isLoading">
    <div class="content">
      <!-- <img class="icon rotate" :src="baseImage1.loading" alt="" /> -->
      <div class="text">{{ loadingText || "加载中.." }}</div>
    </div>
  </div>
</template>
<script setup>
import { ref, onMounted, reactive, watch } from "vue";
// import baseImage1 from '../assets/baseImage1.json'
const props = defineProps(["loadingText", "show"]);
const isLoading = ref(false);
const showLoading = () => {
  isLoading.value = true;
};
const hideLoading = () => {
  isLoading.value = false;
};
defineExpose({
  showLoading,
  hideLoading,
});
</script>
<style lang="scss" scoped>
.loading-container {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
  // background-color: #ffffff;
  // z-index: 999;
}
.content {
  display: flex;
  justify-content: center;
  align-items: center;
  flex-direction: column;
}
.icon {
  width: 68px;
  height: 70px;
}
.text {
  padding-top: 10px;
  font-family: PingFangSC-Regular;
  font-size: 28px;
  color: #979797;
  text-align: center;
  font-weight: 400;
}

.rotate {
  -webkit-animation: rotateIn 1s linear infinite;
  -moz-animation: rotateIn 1s linear infinite;
}
@-webkit-keyframes rotateIn {
  0% {
    -webkit-transform-origin: center center;
    -webkit-transform: rotate(0);
  }
  100% {
    -webkit-transform-origin: center center;
    -webkit-transform: rotate(360deg);
  }
}
@-moz-keyframes rotateIn {
  0% {
    -moz-transform-origin: center center;
    -moz-transform: rotate(0);
  }
  100% {
    -moz-transform-origin: center center;
    -moz-transform: rotate(360deg);
  }
}
</style>
