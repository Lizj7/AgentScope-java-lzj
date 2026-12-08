import { ref, watch } from 'vue';

/**
 * 历史对话列表搜索过滤与状态判定（单一职责）：
 * - 维护全部/已归档 Tab 元信息与搜索词客户端实时过滤
 * - 提供未读结果红点判定
 */
export function useHistoryFilter(props, emit) {
  const keyword = ref('');
  const filteredHistoryList = ref([]);

  const tabList = [
    { label: '全部对话', value: 'active' },
    { label: '已归档', value: 'archived' },
  ];

  const hasUnread = (item) => Boolean(item?.hasUnreadResult || item?.readStatus === 1);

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

  watch(
    () => props.historyList,
    (list) => {
      applyFilter(list || []);
    },
    { immediate: true, deep: true }
  );

  const onSearch = () => {
    applyFilter(props.historyList || []);
    emit('search', keyword.value.trim());
  };

  const onTabChange = (tab) => {
    if (tab === props.activeTab) return;
    emit('tab-change', tab);
  };

  return {
    keyword,
    filteredHistoryList,
    tabList,
    hasUnread,
    onSearch,
    onTabChange,
  };
}
