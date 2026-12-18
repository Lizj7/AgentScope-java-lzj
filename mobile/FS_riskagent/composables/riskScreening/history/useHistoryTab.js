import { ref } from 'vue';

/**
 * 历史对话 Tab 状态与配置
 */
export function useHistoryTab() {
  // 当前 Tab：'active'（全部对话） | 'archived'（已归档）
  const historyTab = ref('active');

  // Tab 配置
  const tabList = [
    { label: '全部对话', value: 'active' },
    { label: '已归档', value: 'archived' },
  ];

  return {
    historyTab,
    tabList,
  };
}
