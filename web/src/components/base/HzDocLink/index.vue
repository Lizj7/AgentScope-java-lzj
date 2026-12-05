<template>
  <span class="content">
    <slot>无内容</slot>
    <DocLink
      v-if="hasDocLink"
      class="img-doc-link"
      :link-params="manualLinkOutlineList[actualMenuId]"
      :style="imgStyle"
    />
  </span>
</template>

<script setup>
import DocLink from "@/components/base/HzDocLink/DocLink.vue";
import { computed, ref, onMounted } from "vue";
import useAppStore from "@/stores/base/app";
import { useRoute } from "vue-router";
defineOptions({
  name: "HzDocLink",
});
// 定义组件属性
const props = defineProps({
  menuId: {
    type: Number,
  },
});

// 组合式API
const store = useAppStore();
const route = useRoute();

// 响应式数据
const actualMenuId = ref(null);
const imgStyle = ref({
  transform: "translate(4px, 0px)",
});

// 计算属性
const manualLinkOutlineList = computed(() => store.manualLinkOutlineList);
const hasDocLink = computed(
  () => manualLinkOutlineList.value[actualMenuId.value],
);

// 生命周期钩子
onMounted(() => {
  actualMenuId.value = props.menuId || route.meta.id;
});
</script>

<style lang="scss" scoped>
.content {
  display: inline-flex;
  align-items: center;
  .img-doc-link {
    width: 16px;
    height: 16px;
    cursor: pointer;
  }
}
</style>
