<template>
  <div />
</template>

<script setup>
import { ref, onUnmounted, onBeforeUnmount } from "vue";
defineOptions({
  name: "EventConnect",
});
const props = defineProps({
  source: {
    type: String,
    required: true,
  },
});

const emit = defineEmits(["on-data"]);
const sse = ref(null);

//数据接收
const esOnMsg = (e) => {
  emit("on-data", JSON.parse(e.data) || {});
};

const esOnOpen = () => {
  // console.log('open')
};

//错误链接
const esOnErr = () => {
  sse.value?.close();
};

const initSource = () => {
  const es = new EventSource(process.env.VUE_APP_BASEURL + `${props.source}`);
  sse.value = es;
  sse.value.onmessage = esOnMsg;
  sse.value.onopen = esOnOpen;
  sse.value.onerror = esOnErr;
};

const esClose = () => {
  sse.value?.close();
};

onUnmounted(() => {
  sse.value?.close();
});

// 路由离开时的处理
onBeforeUnmount(() => {
  sse.value?.close();
});

initSource();
</script>

<style scoped></style>
