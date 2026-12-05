<template>
  <div>
    <!--<hz-button @click="wsOnOpen">socketIO</hz-button>-->
    <!--<hz-button @click="initSocket">socketIOcon</hz-button>-->
    <!--<hz-button @click="wsClose">socketIOClose</hz-button>-->
  </div>
</template>

<script setup>
import Cookies from "js-cookie";
import { ref, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
defineOptions({
  name: "Socket",
});
const props = defineProps({
  ws: {
    type: String,
    required: true,
  },
});

const emit = defineEmits(["on-data"]);

const socketIo = ref(null);
const router = useRouter();

// send
const wsOnSend = (data) => {
  socketIo.value?.send(data);
};

// 数据接收
const wsOnMsg = (e) => {
  emit("on-data", JSON.parse(e.data) || {});
};

const wsOnOpen = () => {
  let data = { msg: "socket-connection" };
  wsOnSend(JSON.stringify(data));
};

// 重连
const wsOnErr = () => {
  // console.log('重新连接')
  // initSocket()
};

const wsOnClose = () => {
  // console.log('断开连接')
};

const initSocket = () => {
  const ws = `ws://${window.location.host}${process.env.VUE_APP_BASEURL}${props.ws}`;
  let token = Cookies.get("token");
  socketIo.value = new WebSocket(ws, [token]);
  socketIo.value.onmessage = wsOnMsg;
  socketIo.value.onopen = wsOnOpen;
  socketIo.value.onerror = wsOnErr;
  socketIo.value.onclose = wsOnClose;
};

const wsClose = () => {
  socketIo.value.close();
};

// 路由守卫
router.beforeEach((_, __, next) => {
  socketIo.value?.close();
  next();
});

onMounted(() => {
  initSocket();
});

onUnmounted(() => {
  socketIo.value.close();
});
</script>

<style scoped></style>
