import { useRouter } from 'vue-router';
import { alertMessage } from '@/common/utils/toolJS/messageToast';
import { previewMobileWorkspaceFile } from '@/pages/FS_riskagent/apis/agent';

/**
 * 工作区产物预览
 * - 调用 previewMobileWorkspaceFile 获取预览 URL
 * - 有 URL 则路由跳转到 openWebView 页面预览文件
 */
export function useWorkspaceFilePreview(conversationId, task) {
  const router = useRouter();

  async function openPreview(file) {
    if (!file || !conversationId.value) return;

    try {
      const res = await previewMobileWorkspaceFile(
        conversationId.value,
        file.sessionId || task.value?.id,
        file.target
      );
      // 接口返回 URL 地址
      const fileUrl = res?.result || '';
      console.log('res fileUrl', fileUrl)
      if (fileUrl) {
        router.push({
          path: '/FS_CommonPage/openWebView',
          query: { fileUrl, fileName: file.fileName || '' },
        });
      } else {
        alertMessage('未获取到文件预览地址');
      }
    } catch (err) {
      alertMessage(err?.message || '文件预览加载失败');
    }
  }

  return {
    openPreview,
  };
}
