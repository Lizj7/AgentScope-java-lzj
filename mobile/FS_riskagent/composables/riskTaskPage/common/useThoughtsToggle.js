import { ref, nextTick } from 'vue';

/**
 * 思考过程展开/收起状态管理
 * @param {import('vue').Ref} executionScrollRef - 滚动容器
 * @param {import('vue').Ref} messageList - 备用滚动容器
 */
export function useThoughtsToggle(executionScrollRef, messageList) {
  // 每条消息的"思考过程"展开状态，key 为 message.id
  const expandedThoughts = ref({});

  // 切换某条消息的思考过程展开/收起
  const toggleThoughts = (messageId) => {
    const wasCollapsed = !expandedThoughts.value[messageId];
    expandedThoughts.value[messageId] = !expandedThoughts.value[messageId];
    // 从收起变为展开时，等待 DOM 更新后向下滚动 30px
    if (wasCollapsed) {
      nextTick(() => {
        const target = executionScrollRef.value || messageList.value;
        target?.scrollBy?.({ top: 50, behavior: "smooth" });
      });
    }
  };

  return { expandedThoughts, toggleThoughts };
}
