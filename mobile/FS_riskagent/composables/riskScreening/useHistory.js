import { ref } from 'vue';
import { conversations } from '@/pages/FS_riskagent/router/api';
import {
  archiveConversation,
  unarchiveConversation,
  renameConversation,
} from '@/pages/FS_riskagent/apis/agent';
import { alertMessage, modalConfirm } from '@/common/utils/toolJS/messageToast';

export function useHistory() {
  const rightPopupShow = ref(false);
  const historyList = ref([]);
  const historyTab = ref('active'); // 'active' | 'archived'
  const searchKeyword = ref('');
  const historyLoading = ref(false);

  const loadHistoryList = async (
    tab = historyTab.value,
    keyword = searchKeyword.value
  ) => {
    historyTab.value = tab;
    searchKeyword.value = keyword;
    historyLoading.value = true;
    try {
      const params = {
        archived: tab === 'archived',
      };
      const trimmed = String(keyword || '').trim();
      if (trimmed) {
        params.keyword = trimmed;
      }
      const res = await conversations(params);
      if (res?.success) {
        historyList.value = Array.isArray(res.result) ? res.result : [];
      } else if (Array.isArray(res)) {
        historyList.value = res;
      }
    } catch (err) {
      console.error('加载历史对话列表失败:', err);
    } finally {
      historyLoading.value = false;
    }
  };

  // 控制右侧弹窗开关，打开时自动刷新获取最新未读红点与后台任务状态
  const onRightClick = () => {
    rightPopupShow.value = !rightPopupShow.value;
    if (rightPopupShow.value) {
      void loadHistoryList(historyTab.value, searchKeyword.value);
    }
  };

  // 归档指定会话
  const handleArchive = async (item) => {
    if (!item?.id) return;
    try {
      await modalConfirm({
        title: '归档对话',
        message: `确定要将“${item.title || '未命名对话'}”移入已归档吗？`,
        confirmButtonText: '归档',
        cancelButtonText: '取消',
      });
    } catch {
      return;
    }
    try {
      await archiveConversation(item.id);
      alertMessage('已归档该对话');
      await loadHistoryList(historyTab.value, searchKeyword.value);
    } catch (err) {
      console.error('归档对话失败:', err);
      alertMessage(err?.message || '归档失败，请稍后重试');
    }
  };

  // 取消归档指定会话
  const handleUnarchive = async (item) => {
    if (!item?.id) return;
    try {
      await unarchiveConversation(item.id);
      alertMessage('已还原至全部对话');
      await loadHistoryList(historyTab.value, searchKeyword.value);
    } catch (err) {
      console.error('取消归档失败:', err);
      alertMessage(err?.message || '还原失败，请稍后重试');
    }
  };

  // 重命名指定会话
  const handleRename = async (item, newTitle) => {
    const trimmed = String(newTitle || '').trim();
    if (!item?.id || !trimmed) return false;
    if (trimmed.length > 120) {
      alertMessage('标题长度不能超过 120 个字符');
      return false;
    }
    try {
      await renameConversation(item.id, trimmed);
      alertMessage('重命名成功');
      await loadHistoryList(historyTab.value, searchKeyword.value);
      return true;
    } catch (err) {
      console.error('重命名对话失败:', err);
      alertMessage(err?.message || '重命名失败，请稍后重试');
      return false;
    }
  };

  return {
    rightPopupShow,
    historyList,
    historyTab,
    searchKeyword,
    historyLoading,
    loadHistoryList,
    onRightClick,
    handleArchive,
    handleUnarchive,
    handleRename,
  };
}
