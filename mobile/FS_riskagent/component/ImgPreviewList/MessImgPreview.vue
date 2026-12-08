<template>
  <div class="mess-img-preview">
    <!-- 聊天消息中的小图 -->
    <van-image
      v-if="imgBase64"
      class="msg-thumb"
      fit="contain"
      :src="imgBase64"
      @click="showPreview = true"
    >
      <template v-slot:loading>
        <van-loading type="spinner" size="20" />
      </template>
    </van-image>
    <!-- loading 占位 -->
    <van-loading v-else-if="loading" type="spinner" size="20" />
    <span v-else-if="loadError" class="error-text">图片加载失败</span>

    <!-- 大图预览，复用 previewImage.vue，isStatic=true 避免对 base64 做 URL 拼接 -->
    <PreviewImage
      ref="previewImageRef"
      v-model="showPreview"
      :images="previewImages"
      :showDownload="false"
      isStatic
    />
  </div>
</template>

<script setup>
import { ref, watch } from "vue";
import { agentImgPreview } from "@/pages/FS_riskagent/apis/agent/index.js";
import PreviewImage from "./PreviewImage.vue";

const props = defineProps({
  /** 图片地址路径（服务端路径），组件据此调用 agentImgPreview 获取 base64 */
  imgPath: {
    type: String,
    default: "",
  },
});

const loading = ref(false);
const loadError = ref(false);
const imgBase64 = ref("");
const showPreview = ref(false);
const previewImageRef = ref(null);

// 调用接口获取图片 base64
const fetchImgBase64 = async (path) => {
  if (!path) {
    imgBase64.value = "";
    return;
  }
  loading.value = true;
  loadError.value = false;
  try {
    const res = await agentImgPreview({ path });
    imgBase64.value = res?.dataUrl || "";
    if (!imgBase64.value) {
      loadError.value = true;
    }
  } catch (err) {
    console.log("[messImgPreview] 获取图片失败:", err);
    loadError.value = true;
    imgBase64.value = "";
  } finally {
    loading.value = false;
  }
};

// 监听路径变化，自动获取 base64
watch(
  () => props.imgPath,
  (val) => {
    fetchImgBase64(val);
  },
  { immediate: true }
);

// previewImage 需要的 images 数组
const previewImages = ref([]);
watch(
  imgBase64,
  (val) => {
    previewImages.value = val ? [val] : [];
  },
  { immediate: true }
);
</script>

<style lang="scss" scoped>
.mess-img-preview {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  .msg-thumb {
    cursor: pointer;
    max-width: 180px;
    max-height: 192px;
    border-radius: 8px;
    overflow: hidden;
    :deep(img) {
      max-width: 180px;
      max-height: 192px;
      object-fit: contain;
    }
  }
  .error-text {
    font-size: 24px;
    color: #999;
  }
}
</style>
