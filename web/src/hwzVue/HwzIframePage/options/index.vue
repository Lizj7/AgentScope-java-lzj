<template>
  <div></div>
</template>
<script>
import { ElLoading, ElMessage } from "element-plus";
import useAppStore from "@/stores/base/app";
export default {
  //选项式API写法
  name: "HwzIframePage",
  beforeRouteEnter(to, _from, next) {
    const title = to.params.title || to.query.title;
    const src = to.params.src || to.query.src;
    const id = to.params.id || to.query.id;
    if (src) {
      next((vm) => {
        vm.src = src;
        vm.id = id;
        vm.title = title;
        vm.onToggle(id);
      });
    } else {
      ElMessage({
        type: "error",
        message: "参数不全，无法正常打开页面",
      });
      next(false);
    }
  },
  beforeRouteUpdate(to, _from, next) {
    const title = to.params.title || to.query.title;
    const src = to.params.src || to.query.src;
    const id = to.params.id || to.query.id;
    if (src) {
      this.src = src;
      this.id = id;
      this.title = title;
      this.onToggle(id);
    } else {
      ElMessage({
        type: "error",
        message: "参数不全，无法正常打开页面",
      });
    }
    next();
  },
  props: {},
  data() {
    return {
      title: "",
      src: "",
      load: null,
      id: "",
      iframes: {},
    };
  },
  computed: {
    vuexTabsList() {
      const appStore = useAppStore();
      return appStore.tagNavList;
    },
    tabs() {
      return this.vuexTabsList.filter((item) => item.name === "HwzIframePage");
    },
    srcCompute() {
      if (this.src.startsWith("http")) {
        return this.src;
      }
      return this.src;
    },
  },
  watch: {
    tabs: {
      handler: "onVuex",
      immediate: true,
    },
  },
  beforeUnmount() {
    this.iframes = {};
    const ele = document.querySelector(".router2");
    ele && (document.querySelector(".router2").innerHTML = "");
  },
  methods: {
    onVuex(v1) {
      this.onDelItem(v1);
    },
    onload() {
      this.load && this.load.close();
    },
    createIframe(id) {
      const iframe = document.createElement("iframe");
      iframe.src = this.srcCompute;
      iframe.height = "100%";
      iframe.width = "100%";
      iframe.allowfullscreen = "allowfullscreen";
      iframe.style.display = "block";
      iframe.onload = this.onload;
      const his = document.getElementById(`IframePage${id}`);
      if (his) {
        document.querySelector(".router2").removeChild(his);
        delete this.iframes[`IframePage${id}`];
      }
      //嵌套div中
      const iframes = document.createElement("div");
      iframes.id = "IframePage" + id;
      iframes.appendChild(iframe);
      document.querySelector(".router2").appendChild(iframes);
      this.load = ElLoading.service({
        target: iframes,
      });
      this.iframes[`IframePage${id}`] = iframes;
    },
    onToggleIframe(id) {
      for (const k in this.iframes) {
        this.iframes[k].style.display =
          `IframePage${id}` === this.iframes[k].id ? "block" : "none";
      }
    },
    onHiddenIframe() {
      for (const k in this.iframes) {
        this.iframes[k].style.display = "none";
      }
    },
    onToggle(id, from) {
      this.$nextTick(() => {
        if (this.iframes[`IframePage${id}`]) {
          this.onToggleIframe(id);
        } else {
          this.onHiddenIframe();
          this.createIframe(id);
        }
      });
    },
    onDelItem(list) {
      console.log(list);
      const arr = list.map(
        (item) => `IframePage${item.params.id || item.query.id}`,
      );
      for (const k in this.iframes) {
        if (!arr.includes(k)) {
          delete this.iframes[k];
          const element = document.getElementById(k);
          if (element) {
            document.querySelector(".router2").removeChild(element);
          }
        }
      }
    },
  },
};
</script>

<style scoped lang="scss">
iframe {
  overflow: hidden;
  border: 0 none;
  position: absolute;
}
</style>
