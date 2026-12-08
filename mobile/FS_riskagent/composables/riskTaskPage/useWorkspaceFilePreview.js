import { ref, onBeforeUnmount } from 'vue';
import { alertMessage } from '@/common/utils/toolJS/messageToast';
import { previewMobileWorkspaceFile } from '@/pages/FS_riskagent/apis/agent';
import {
  classifyPreviewKind,
  decodeBase64Utf8,
  base64ToBlobUrl,
  openWithExternalDocPreview,
} from '@/pages/FS_riskagent/utils/workspacePreviewAdapter';

/**
 * 工作区产物 Base64 预览弹窗控制（单一职责）：
 * - 拉取 Base64 JSON 预览数据并尝试对接内网文档中台钩子
 * - 管理 Markdown/文本/图片/PDF 预览状态、Blob URL 回收与复制 Base64
 */
export function useWorkspaceFilePreview(props) {
  const previewVisible = ref(false);
  const previewFile = ref(null);
  const previewLoading = ref(false);
  const previewError = ref('');
  const previewKind = ref('');
  const previewText = ref('');
  const previewBase64 = ref('');
  const previewDataUrl = ref('');
  const previewBlobUrl = ref('');
  const previewMediaType = ref('');
  const previewSizeBytes = ref(0);
  const imageZoomVisible = ref(false);

  let previewSeq = 0;

  function revokeBlob() {
    if (previewBlobUrl.value) {
      URL.revokeObjectURL(previewBlobUrl.value);
      previewBlobUrl.value = '';
    }
  }

  function cleanupPreview() {
    previewSeq++;
    revokeBlob();
    previewLoading.value = false;
    previewError.value = '';
    previewKind.value = '';
    previewText.value = '';
    previewBase64.value = '';
    previewDataUrl.value = '';
    previewMediaType.value = '';
    previewSizeBytes.value = 0;
    imageZoomVisible.value = false;
  }

  async function openPreview(file) {
    if (!file || !props.conversationId) return;
    previewFile.value = file;
    previewVisible.value = true;
    const seq = ++previewSeq;
    previewLoading.value = true;
    previewError.value = '';
    revokeBlob();
    previewText.value = '';
    previewBase64.value = '';
    previewDataUrl.value = '';
    previewKind.value = '';

    try {
      const res = await previewMobileWorkspaceFile(props.conversationId, file.target);
      if (seq !== previewSeq) return;
      const payload = res?.result || res || {};
      const base64 = payload.base64 || '';
      const mediaType = payload.mediaType || file.mediaType || 'application/octet-stream';
      const dataUrl =
        payload.dataUrl || (base64 ? `data:${mediaType};base64,${base64}` : '');
      const fileName = payload.fileName || file.fileName || '';
      previewBase64.value = base64;
      previewDataUrl.value = dataUrl;
      previewMediaType.value = mediaType;
      previewSizeBytes.value = payload.sizeBytes || file.sizeBytes || 0;

      const handledExternally = await openWithExternalDocPreview({
        conversationId: props.conversationId,
        target: file.target,
        fileName,
        mediaType,
        base64,
        dataUrl,
      });
      if (handledExternally) {
        previewVisible.value = false;
        return;
      }

      const kind = classifyPreviewKind(fileName, mediaType);
      previewKind.value = kind;
      if (kind === 'markdown' || kind === 'text') {
        previewText.value = payload.textContent || decodeBase64Utf8(base64);
      } else if (kind === 'pdf' && base64) {
        previewBlobUrl.value = base64ToBlobUrl(base64, 'application/pdf');
      }
    } catch (err) {
      if (seq === previewSeq) {
        previewError.value = err?.message || '文件预览加载失败，请稍后重试。';
      }
    } finally {
      if (seq === previewSeq) {
        previewLoading.value = false;
      }
    }
  }

  function openBlobInNewWindow() {
    if (previewBlobUrl.value) {
      window.open(previewBlobUrl.value, '_blank', 'noopener,noreferrer');
    }
  }

  async function copyBase64() {
    if (!previewBase64.value) return;
    try {
      await navigator.clipboard.writeText(previewBase64.value);
      alertMessage('已复制 Base64 数据');
    } catch {
      alertMessage('当前容器不支持剪贴板复制');
    }
  }

  onBeforeUnmount(() => {
    revokeBlob();
  });

  return {
    previewVisible,
    previewFile,
    previewLoading,
    previewError,
    previewKind,
    previewText,
    previewBase64,
    previewDataUrl,
    previewBlobUrl,
    previewMediaType,
    previewSizeBytes,
    imageZoomVisible,
    openPreview,
    cleanupPreview,
    openBlobInNewWindow,
    copyBase64,
  };
}
