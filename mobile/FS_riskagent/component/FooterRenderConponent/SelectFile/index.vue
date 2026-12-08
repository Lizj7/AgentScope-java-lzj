<template>
  <transition name="select-file-fade" appear>
    <div class="select-file-control no-select">
      <div class="select-item" :style="itemStyle" v-for="item in btnList" :key="item.type" @click="handleSelect(item.type)">
        <img :src="item.icon" :alt="item.label" />
        <div class="text">{{ item.label }}</div>
      </div>
    </div>
  </transition>
</template>
<script setup>
import { ref, computed } from "vue";
import cameraIcon from "./image/camera.png";
import albumIcon from "./image/image.png";
import fileIcon from "./image/folder.png";
import docIcon from "./image/doc.png";
const emits = defineEmits(["selectFileTypeFun"]);
const props = defineProps({
  showBtns: {
    type: Array,
    default: () => ["camera", "album", "file", "cloutDoc"],
  },
  itemStyle: {
    type: Object,
    default: {},
  },
});

// 按钮配置列表
const btnConfig = {
  camera: { icon: cameraIcon, label: "相机" },
  album: { icon: albumIcon, label: "相册" },
  // file: { icon: fileIcon, label: "文件" },
  // cloutDoc: { icon: docIcon, label: "云文档" },
};

// 根据 showBtns 生成按钮列表
const btnList = computed(() => {
  return props.showBtns
    .filter((type) => btnConfig[type])
    .map((type) => ({
      type,
      ...btnConfig[type],
    }));
});

// 动态列数（用于 grid 布局）
const columnCount = computed(() => {
  const count = props.showBtns.length;
  // 根据数量调整列数，保持美观布局
  if (count === 1) return 1;
  if (count <= 3) return count;
  return 4;
});

// 处理选择事件
const handleSelect = (type) => {
  emits("selectFileTypeFun", type);
};
</script>
<style lang="scss" scoped>
.select-file-control {
  width: 100%;
  padding-top: 20px;
  display: grid;
  gap: 23px;
  grid-template-columns: repeat(v-bind(columnCount), 1fr);
  .select-item {
    width: 100%;
    height: 140px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    background-color: #fff;
    border-radius: 16px;
    img {
      width: 48px;
    }
    .text {
      margin-top: 10px;
      font-family: PingFangSC-Regular;
      font-size: 28px;
      color: #333333;
      letter-spacing: 0;
      font-weight: 400;
    }
  }
}

// 过渡动画样式
.select-file-fade-enter-active {
  transition: all 0.3s ease-out;
}

.select-file-fade-leave-active {
  transition: all 0.3s cubic-bezier(1, 0.5, 0.8, 1);
}

.select-file-fade-enter-from,
.select-file-fade-leave-to {
  transform: translateY(20px);
  opacity: 0;
}
</style>
