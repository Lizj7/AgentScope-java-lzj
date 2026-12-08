<template>
  <div class="page-layout" :style="{ height: appContainerHieght ? appContainerHieght + 'px' : '100vh' }">
    <div class="page-header">
      <slot name="header" />
    </div>
    <slot name="topcontent" />
    <div class="page-content" :style="contentStyle">
      <slot />
    </div>
    <div class="page-footer" v-if="footer" v-enable-scroll>
      <slot name="footer" />
    </div>
  </div>
</template>
<script setup>
import { ref, onMounted, watch } from "vue";
import { storeToRefs } from "pinia";
import { useRoute } from "vue-router";
import { useCommonArgument } from "../store/index";
import { isIOS } from "../utils/tools";
const { isWorkflowInputFocus } = storeToRefs(useCommonArgument());
const emits = defineEmits(["focusOnchange"]);
const props = defineProps({
  header: {
    type: Boolean,
    default: () => true,
  },
  footer: {
    type: Boolean,
    default: false,
  },
  contentStyle: {
    type: Object,
    default: {},
  },
  title: {
    type: String,
    default: "",
  },
  isPageScroll: {
    type: Boolean,
    default: true,
  },
});

const appContainerHieght = ref(0);
onMounted(() => {
  //视觉视口API
  if ("visualViewport" in window && isIOS()) {
    const visualViewport = window.visualViewport;
    const height = window.innerHeight;
    visualViewport.addEventListener("resize", function () {
      if (!props.isPageScroll) return;
      if (isWorkflowInputFocus.value) {
        appContainerHieght.value = 0;
        return;
      } else {
        const keyboardHeight = height - visualViewport.height;
        appContainerHieght.value = visualViewport.height;
        if (keyboardHeight > 100) {
          emits("focusOnchange");
          setTimeout(() => {
            window.scrollTo({ top: 0 }); // 页面上滑以确保输入框可见
          }, 100);
        }
      }
    });
  }
});
</script>
<style lang="scss" scoped>
.page-layout {
  position: relative;
  height: 100vh;
  width: 100%;
  display: flex;
  flex-direction: column;
}
.page-content {
  height: 100%;
  overflow-y: scroll;
}
.page-footer {
  position: relative;
  width: 100%;
}
</style>
