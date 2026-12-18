import { ref } from 'vue';

/**
 * 历史对话弹窗显隐控制
 */
export function useHistoryPopup() {
  // 弹窗显隐
  const rightPopupShow = ref(false);

  /**
   * 打开弹窗
   */
  const openPopup = () => {
    rightPopupShow.value = true;
  };

  /**
   * 关闭弹窗
   */
  const closePopup = () => {
    rightPopupShow.value = false;
  };

  return {
    rightPopupShow,
    openPopup,
    closePopup,
  };
}
