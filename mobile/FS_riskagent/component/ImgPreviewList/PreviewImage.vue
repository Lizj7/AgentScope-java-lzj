<template>
  <van-image-preview teleport="body" ref="imagePreviewRef" v-model:show="visible" :images="imageList" :show-index="false" swipeDuration="500" @change="onChange">
    <template v-slot:cover>
      <div class="close-block" :style="privewStyle">
        <img class="close-icon" src="./close_icon.png" width="20" height="20" @click="visible = false" />
        <div class="index">{{ privewIndex + 1 }} / {{ imageList.length }}</div>
        <div class="dl-btn" @click="onClick" v-if="showDownload">
          <img src="./dl_icon.png" width="16" height="16" />
          <span style="color: #fff">下载原图</span>
        </div>
        <div class="footer-content">
          <slot name="footer-content" />
        </div>
      </div>
    </template>
  </van-image-preview>
</template>
<script setup>
import { ref, watchEffect, nextTick, watch, computed } from "vue";
import { alertMessage, showLoading, closeLoading } from "@/common/utils/toolJS/messageToast";
import { pxTovw, isIOS, isHarmony } from "../../utils/tools";
import { commonImageDownLoadUrl } from "../../utils/tools";
const emit = defineEmits(["update:modelValue", "update:index"]);
const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false,
  },
  images: {
    type: Array,
    default: [],
  },
  outsideImage: {
    //外网地址
    type: Array,
    default: [],
  },
  showDownload: {
    type: Boolean,
    default: true,
  },
  // 本地文件
  isStatic: {
    type: Boolean,
    default: false,
  },
});
const imagePreviewRef = ref(null);
const privewIndex = ref(0);
const privewStyle = computed(() => {
  return {
    paddingTop: pxTovw(isHarmony() ? 60 : isIOS() ? 108 : 0),
  };
});
let visible = computed({
  get: () => props.modelValue,
  set: (val) => {
    emit("update:modelValue", val);
  },
});
const imageList = computed(() => {
  if (props.isStatic) return props.images;
  const insideImage = props.images.map((item) => commonImageDownLoadUrl(item));
  const newImagelist = [...props.outsideImage, ...insideImage];
  return newImagelist;
});

const gotoIndex = async (index) => {
  privewIndex.value = index;
  await nextTick();
  imagePreviewRef.value && imagePreviewRef.value.swipeTo(privewIndex.value);
};
const onChange = (index) => {
  privewIndex.value = index;
};

const onClick = () => {
  showLoading("下载中...");
  tt.invokeCustomAPI({
    name: "download",
    args: {
      url: imageList.value[privewIndex.value],
      hiddenLoading: true,
      fileName: new Date().getTime() + ".png", //没有则不传
    },
    success: (res) => {
      alertMessage("下载成功");
      console.log("[res]", res);
      closeLoading();
    },
    fail: (err) => {
      console.log("[err]", err);
      closeLoading();
      alertMessage("下载失败");
    },
  });
};

defineExpose({ gotoIndex });

watchEffect(() => {
  emit("update:index", privewIndex.value);
});
</script>
<style lang="scss" scoped>
.van-image-preview {
}
.close-block {
  pointer-events: auto;
  position: relative;
  width: 100vw;
  .close-icon {
    position: absolute;
    right: 30px;
    top: 30px;
    width: 72px;
    height: 72px;
    padding: 12px;
    border-radius: 50%;
    background: rgba(0, 0, 0, 0.45);
    box-sizing: border-box;
    object-fit: contain;
    transition: background 0.2s ease;
    &:active {
      background: rgba(0, 0, 0, 0.7);
    }
  }
  .index {
    flex: 1;
    text-align: center;
    color: #fff;
    white-space: nowrap;
    font-size: 28px;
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
.footer-content {
  position: fixed;
  left: 0;
  bottom: 0;
  width: 100%;
}
</style>
