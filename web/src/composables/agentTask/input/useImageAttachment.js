import { ref, watch } from 'vue'
import { uploadImage, previewFile } from '@/apis/agent'

/**
 * 对话图片附件与消息历史图片预览缓存（单一职责）：
 * - 管理输入区图片选择、上传、预览与移除
 * - 自动按需加载对话历史中用户消息图片的 Base64 预览地址
 */
export function useImageAttachment({ conversation, busy, loading, generating, error }) {
  const imageInputRef = ref(null)
  const attachedImages = ref([])
  const fileImagePath = ref('')
  const previewUrlMap = ref({})

  function handleImageUpload() {
    if (busy.value || loading.value || generating.value) {
      return
    }
    imageInputRef.value?.click()
  }

  async function loadPreviewUrl(filePath) {
    if (!filePath || previewUrlMap.value[filePath]) {
      return
    }
    try {
      const res = await previewFile({ path: filePath })
      const previewData = res?.result || res
      const dataUrl = previewData?.dataUrl || ''
      if (dataUrl) {
        previewUrlMap.value = { ...previewUrlMap.value, [filePath]: dataUrl }
      }
    } catch (err) {
      // 忽略单张历史图片预览加载失败
    }
  }

  async function onImageFileChange(event) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) {
      return
    }
    if (!file.type.startsWith('image/')) {
      error.value = '请选择图片文件'
      return
    }
    if (attachedImages.value.length >= 1) {
      error.value = '最多只能上传一张图片'
      return
    }
    try {
      const formData = new FormData()
      formData.append('file', file)
      const uploadRes = await uploadImage(formData)
      const filePath = uploadRes?.result || uploadRes?.data?.result
      if (!filePath) {
        fileImagePath.value = ''
        throw new Error('图片上传失败，未返回图片地址')
      }
      fileImagePath.value = filePath
      const previewRes = await previewFile({ path: filePath })
      const previewData = previewRes?.result || previewRes
      const dataUrl = previewData?.dataUrl
      if (!dataUrl) {
        throw new Error('图片预览失败，未返回图片数据')
      }
      attachedImages.value = [dataUrl]
    } catch (err) {
      error.value = err.message || '图片上传失败'
    }
  }

  function removeAttachedImage(index) {
    attachedImages.value.splice(index, 1)
  }

  function clearAttachedImages() {
    attachedImages.value = []
    fileImagePath.value = ''
  }

  watch(
    () => conversation.value?.messages?.length,
    () => {
      conversation.value?.messages?.forEach((message) => {
        if (
          message.role === 'user' &&
          message.filePath &&
          !previewUrlMap.value[message.filePath]
        ) {
          loadPreviewUrl(message.filePath)
        }
      })
    }
  )

  return {
    imageInputRef,
    attachedImages,
    fileImagePath,
    previewUrlMap,
    handleImageUpload,
    onImageFileChange,
    removeAttachedImage,
    clearAttachedImages
  }
}
