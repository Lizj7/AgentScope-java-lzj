import { ref } from 'vue';

export function useImageSelect() {
  // 保存已选图片，发送时从 ChatInputBar 读取
  const selectedImages = ref([]);

  // ChatInputBar 图片选择/删除回调
  const onSelectImage = (images) => {
    selectedImages.value = images || [];
  };

  return { selectedImages, onSelectImage };
}
