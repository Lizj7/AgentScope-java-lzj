<template>
  <div>
    <div class="img-preview-list hidden-scrollBar" :style="previewStyle">
      <div class="img-item" v-for="(item, index) in newImageList" :key="item" @click="handleClick(index)">
        <van-image width="100%" height="100%" :src="item" :lazy-load="false" fit="cover" @click="showPreview = true">
          <template v-slot:loading>
            <van-loading type="spinner" size="20" />
          </template>
        </van-image>
        <div class="del-img" v-if="showDelIcon">
          <van-icon name="clear" size="20" color="red" @click="$emit('delImage', index)" />
        </div>
      </div>
      <div class="img-item upload-btn" v-if="showUpload">
        <van-icon name="plus" size="20" @click="$emit('upload')" />
      </div>
    </div>
    <PreviewImage ref="previewImageRef" v-model="showPreview" :showFooter="showFooter" :images="proviewImgList" :positionIndex="positionIndex">
      <template #footer-content="{ currentIndex }" v-if="showFooter">
        <slot name="footer-content" :currentIndex="currentIndex" />
      </template>
    </PreviewImage>
  </div>
</template>
<script setup>
import { ref, onMounted, reactive, watch, computed, nextTick } from "vue";
import { commonImageDownLoadUrl } from "../../utils/tools";
import PreviewImage from "./PreviewImage.vue";
const emits = defineEmits(["delImage", "upload"]);
const props = defineProps({
  images: {
    type: Array,
  },
  imgItemHeight: {
    type: String,
    default: "192px",
  },
  imgItemWidth: {
    type: String,
    default: "180px",
  },
  justifyContent: {
    type: String,
    default: "flex-start",
  },
  previewStyle: {
    type: Object,
    default: () => {},
  },
  showDelIcon: {
    type: Boolean,
    default: false,
  },
  showUpload: {
    type: Boolean,
    default: false,
  },
  showFooter: {
    type: Boolean,
    default: false,
  },
});
const previewImageRef = ref(null);
const showPreview = ref(false);
const proviewImgList = computed(() => {
  return props.images || [];
});
const newImageList = computed(() => {
  return proviewImgList.value.map((item) => commonImageDownLoadUrl(item));
});
const positionIndex = ref(-1);
const handleClick = (index) => {
  positionIndex.value = index;
  if (previewImageRef.value) {
    previewImageRef.value?.gotoIndex(index);
  }
};
</script>
<style lang="scss" scoped>
.img-preview-list {
  display: flex;
  /* 使用flex布局实现横向排列 */
  overflow-x: auto;
  /* 横向滚动 */
  overflow-y: hidden;
  /* 隐藏纵向滚动 */
  white-space: nowrap;
  /* 防止子元素换行 */
  width: 100%;
  /* 根据需要设置宽度 */
  padding: 8px 0;
  /* 添加一些内边距 */
  gap: 8px;
  /* 图片间距 */
  scroll-snap-type: x mandatory;
  /* 可选：滚动吸附效果 */
  -webkit-overflow-scrolling: touch;
  /* iOS平滑滚动 */
  justify-content: v-bind(justifyContent);
}

/* 隐藏滚动条（适用于Webkit浏览器） */
.hidden-scrollBar::-webkit-scrollbar {
  display: none;
}

/* 隐藏滚动条（适用于Firefox等） */
.hidden-scrollBar {
  scrollbar-width: none;
  -ms-overflow-style: none;
}

.img-item {
  position: relative;
  flex: 0 0 auto;
  /* 不伸缩不收缩 */
  width: v-bind(imgItemWidth);
  height: v-bind(imgItemHeight);
  margin-right: 16px;
  border-radius: 16px;
  scroll-snap-align: start;
  /* 可选：滚动吸附对齐 */
  overflow: hidden;
  /* 隐藏溢出内容 */
  position: relative;
  /* 为加载动画定位 */
}

.img-item:last-child {
  margin-right: 0;
  /* 最后一个元素不需要右边距 */
}
.del-img {
  position: absolute;
  width: 40px;
  height: 40px;
  right: -5px;
  top: 0px;
}
.upload-btn {
  display: flex;
  justify-content: center;
  align-items: center;
  background-color: #f0eded;
}

.van-image-preview {
  .close-icon {
    position: absolute;
    top: 108px;
    left: 40px;
  }

  .index {
    position: absolute;
    color: #fff;
    white-space: nowrap;
    font-size: 28px;
    top: 108px;
    left: 340px;
  }

  .dl-btn {
    position: absolute;
    background: #33333370;
    width: 204px;
    height: 72px;
    border-radius: 8px;
    color: #fff;
    white-space: nowrap;
    font-size: 28px;
    top: 1340px;
    left: 278px;
    display: flex;
    justify-content: center;
    align-items: center;
    gap: 16px;
  }
}
</style>
