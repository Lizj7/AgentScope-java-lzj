import { ref } from 'vue';
import { conversations } from '@/pages/FS_riskagent/router/api';

/**
 * 历史对话列表加载
 *
 * @param {import('vue').Ref<string>} historyTab 当前 Tab 的 ref，由 useHistoryTab 提供
 * @param {import('vue').Ref<string>} keyword 搜索关键词的 ref，由 useSearchKeyword 提供
 */
export function useHistoryList(historyTab, keyword) {
  // 历史对话列表数据
  const historyList = ref([]);
  // 列表加载状态
  const historyLoading = ref(false);

  /**
   * 按 Tab 与关键词请求后端历史对话列表
   * @param {string} tab Tab 类型，默认取当前 historyTab
   * @param {string} kw 搜索关键词，默认取当前 keyword
   */
  const loadHistoryList = async (
    tab = historyTab.value,
    kw = keyword.value
  ) => {
    historyTab.value = tab;
    keyword.value = kw;
    historyLoading.value = true;
    try {
      const params = {
        archived: tab === 'archived',
      };
      const trimmed = String(kw || '').trim();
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

  return {
    historyList,
    historyLoading,
    loadHistoryList,
  };
}
