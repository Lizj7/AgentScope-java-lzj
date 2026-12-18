import {
  archiveConversation,
  unarchiveConversation,
} from '@/pages/FS_riskagent/apis/agent';
import { alertMessage, modalConfirm } from '@/common/utils/toolJS/messageToast';

/**
 * 对话归档与取消归档操作
 */
export function useArchiveAction() {
  /**
   * 归档指定会话：弹出确认弹窗 → 调用归档接口
   * @param {Object} item 目标会话对象
   * @returns {Promise<boolean>} 是否归档成功
   */
  const archive = async (item) => {
    if (!item?.id) return false;
    try {
      await modalConfirm({
        title: '归档对话',
        message: `确定要将"${item.title || '未命名对话'}"移入已归档吗？`,
        confirmButtonText: '归档',
        cancelButtonText: '取消',
      });
    } catch {
      return false;
    }
    try {
      await archiveConversation(item.id);
      alertMessage('已归档该对话');
      return true;
    } catch (err) {
      console.error('归档对话失败:', err);
      alertMessage(err?.message || '归档失败，请稍后重试');
      return false;
    }
  };

  /**
   * 取消归档指定会话：调用取消归档接口
   * @param {Object} item 目标会话对象
   * @returns {Promise<boolean>} 是否还原成功
   */
  const unarchive = async (item) => {
    if (!item?.id) return false;
    try {
      await unarchiveConversation(item.id);
      alertMessage('已还原至全部对话');
      return true;
    } catch (err) {
      console.error('取消归档失败:', err);
      alertMessage(err?.message || '还原失败，请稍后重试');
      return false;
    }
  };

  return {
    archive,
    unarchive,
  };
}
