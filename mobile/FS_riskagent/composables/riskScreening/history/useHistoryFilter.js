import { ref } from 'vue';

/**
 * 历史对话列表客户端过滤
 *
 * @param {import('vue').Ref<string>} keyword 搜索关键词的 ref，由 useSearchKeyword 提供
 */
export function useHistoryFilter(keyword) {
  // 客户端过滤后的列表
  const filteredHistoryList = ref([]);

  /**
   * 按当前关键词对列表做客户端过滤
   * @param {Array} list 原始列表
   */
  const applyFilter = (list) => {
    const kw = keyword.value.trim().toLowerCase();
    if (!kw) {
      filteredHistoryList.value = list;
      return;
    }
    filteredHistoryList.value = list.filter((item) =>
      (item.title || '').toLowerCase().includes(kw)
    );
  };

  return {
    filteredHistoryList,
    applyFilter,
  };
}
