/**
 * 历史对话未读状态判定
 */
export function useUnreadStatus() {
  /**
   * 判断指定会话是否有未读任务结果
   * @param {Object} item 会话对象
   * @returns {boolean}
   */
  const hasUnread = (item) => Boolean(item?.hasUnreadResult || item?.readStatus === 1);

  /**
   * 统计列表中未读会话数量
   * @param {Array} list 会话列表
   * @returns {number}
   */
  const countUnread = (list) =>
    Array.isArray(list) ? list.filter((item) => hasUnread(item)).length : 0;

  return {
    hasUnread,
    countUnread,
  };
}
