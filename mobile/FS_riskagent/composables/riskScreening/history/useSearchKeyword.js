import { ref } from 'vue';

/**
 * 搜索关键词状态管理
 */
export function useSearchKeyword() {
  // 当前搜索关键词
  const searchKeyword = ref('');

  /**
   * 设置搜索关键词
   * @param {string} keyword 关键词
   */
  const setSearchKeyword = (keyword) => {
    searchKeyword.value = keyword;
  };

  return {
    searchKeyword,
    setSearchKeyword,
  };
}
