<template>
  <div />
</template>

<script setup>
import { ElLoading, ElMessage } from "element-plus";
import { computed, watch, onBeforeUnmount, nextTick, reactive } from "vue";
import useAppStore from "@/stores/base/app";
defineOptions({
  name: "HwzIframePage",
});
const store = useAppStore();

// 响应式数据和计算属性
const state = reactive({
  title: "",
  src: "",
  load: null,
  id: "",
  iframes: {},
});

const vuexTabsList = computed(() => store.tagNavList);
const tabs = computed(() =>
  vuexTabsList.value.filter((item) => item.name === "HwzIframePage"),
);
const srcCompute = computed(() =>
  state.src.startsWith("http") ? state.src : state.src,
);

// 辅助函数
const onDelItem = (list) => {
  let arr = list.map((item) => `IframePage${item.params.id || item.query.id}`);
  for (let k in state.iframes) {
    if (!arr.includes(k)) {
      delete state.iframes[k];
      document
        .querySelector(".router2")
        .removeChild(document.getElementById(k));
    }
  }
};

const onload = () => state.load && state.load.close();

// iframe相关操作
const createIframe = (id) => {
  let iframe = document.createElement("iframe");
  iframe.src = srcCompute.value;
  iframe.height = "100%";
  iframe.width = "100%";
  iframe.allowfullscreen = "allowfullscreen";
  iframe.style.display = "block";
  iframe.onload = onload;
  let his = document.getElementById(`IframePage${id}`);
  if (his) {
    document.querySelector(".router2").removeChild(his);
    delete state.iframes[`IframePage${id}`];
  }
  //嵌套div中
  let iframes = document.createElement("div");
  iframes.id = "IframePage" + id;
  iframes.appendChild(iframe);
  document.querySelector(".router2").appendChild(iframes);
  state.load = ElLoading.service({
    target: iframes,
  });
  state.iframes[`IframePage${id}`] = iframes;
};

const onToggleIframe = (id) => {
  for (let k in state.iframes) {
    state.iframes[k].style.display =
      `IframePage${id}` === state.iframes[k].id ? "block" : "none";
  }
};

const onHiddenIframe = () => {
  for (let k in state.iframes) {
    state.iframes[k].style.display = "none";
  }
};

const onToggle = (id) => {
  nextTick(() => {
    if (state.iframes[`IframePage${id}`]) {
      onToggleIframe(id);
    } else {
      onHiddenIframe();
      createIframe(id);
    }
  });
};

const onVuex = (v1) => onDelItem(v1);

// 生命周期和监听器
watch(tabs, onVuex, { immediate: true });

onBeforeUnmount(() => {
  state.iframes = {};
  let ele = document.querySelector(".router2");
  ele && (document.querySelector(".router2").innerHTML = "");
});

// 路由守卫
defineExpose({
  beforeRouteEnter(to, next) {
    let src = to.params.src || to.query.src;
    if (src) {
      next((vm) => {
        vm.state.src = src;
        vm.state.id = to.params.id || to.query.id;
        vm.state.title = to.params.title || to.query.title;
        vm.onToggle(vm.state.id);
      });
    } else {
      ElMessage({
        type: "error",
        message: "参数不全，无法正常打开页面",
      });
      next(false);
    }
  },
  beforeRouteUpdate(to, next) {
    let src = to.params.src || to.query.src;
    if (src) {
      state.src = src;
      state.id = to.params.id || to.query.id;
      state.title = to.params.title || to.query.title;
      onToggle(state.id);
    } else {
      ElMessage({
        type: "error",
        message: "参数不全，无法正常打开页面",
      });
    }
    next();
  },
});
</script>

<style scoped lang="scss">
iframe {
  overflow: hidden;
  border: 0 none;
  position: absolute;
}
</style>
