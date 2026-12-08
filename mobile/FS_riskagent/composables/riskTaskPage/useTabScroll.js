import { ref, watch, nextTick } from 'vue';

/**
 * Tab 切换与滚动位置管理
 * @param {import('vue').Ref} activeTab - 当前激活的 tab
 */
export function useTabScroll(activeTab) {
  const executionScrollRef = ref(null);
  const screeningScrollRef = ref(null);
  // 记录各 tab 的滚动位置
  const scrollPositionMap = { execution: 0, screening: 0 };

  // tab 与对应滚动容器 ref 的映射
  const tabScrollRefMap = {
    execution: executionScrollRef,
    screening: screeningScrollRef,
  };

  // 保存指定 tab 的滚动位置
  const saveScrollPosition = (tab) => {
    const el = tabScrollRefMap[tab]?.value;
    if (el) scrollPositionMap[tab] = el.scrollTop;
  };

  // 恢复指定 tab 的滚动位置
  const restoreScrollPosition = (tab) => {
    const el = tabScrollRefMap[tab]?.value;
    if (el) el.scrollTop = scrollPositionMap[tab];
  };

  // 切换 tab 时保存当前滚动位置，并在切换后恢复目标 tab 的滚动位置
  watch(activeTab, (newTab, oldTab) => {
    saveScrollPosition(oldTab);
    nextTick(() => restoreScrollPosition(newTab));
  });

  return { executionScrollRef, screeningScrollRef };
}
