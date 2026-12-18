import { ref } from 'vue';
import { renameConversation } from '@/pages/FS_riskagent/apis/agent';
import { alertMessage } from '@/common/utils/toolJS/messageToast';

/**
 * 重命名弹层状态管理：显隐、目标会话引用、输入框内容、重命名接口操作
 */
export function useRenameModal() {
  // 弹层显隐
  const renameVisible = ref(false);
  // 当前重命名的目标会话对象
  const renameTarget = ref(null);
  // 输入框内容
  const renameInput = ref('');

  /**
   * 打开弹层，回填当前会话标题
   * @param {Object} item 目标会话对象
   */
  const openRenameModal = (item) => {
    renameTarget.value = item;
    renameInput.value = item?.title || '';
    renameVisible.value = true;
  };

  /**
   * 关闭弹层
   */
  const closeRenameModal = () => {
    renameVisible.value = false;
  };

  /**
   * 确认重命名：校验输入 → 调用重命名接口 → 关闭弹层
   * @returns {Promise<boolean>} 是否重命名成功
   */
  const confirmRename = async () => {
    const title = renameInput.value.trim();
    if (!title || !renameTarget.value) {
      return false;
    }
    if (title.length > 120) {
      alertMessage('标题长度不能超过 120 个字符');
      return false;
    }
    try {
      await renameConversation(renameTarget.value.id, title);
      alertMessage('重命名成功');
      closeRenameModal();
      return true;
    } catch (err) {
      console.error('重命名对话失败:', err);
      alertMessage(err?.message || '重命名失败，请稍后重试');
      return false;
    }
  };

  return {
    renameVisible,
    renameTarget,
    renameInput,
    openRenameModal,
    closeRenameModal,
    confirmRename,
  };
}
