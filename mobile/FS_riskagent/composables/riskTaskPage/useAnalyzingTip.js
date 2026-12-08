import { ref, watch, onUnmounted } from 'vue';

/**
 * 分析提示轮播：running 时每 5 秒切换"阶段信息"和"预计用时"
 * @param {import('vue').Ref} shouldPoll - 是否需要轮询（computed）
 */
export function useAnalyzingTip(shouldPoll) {
  // 分析提示轮播索引：0=阶段信息，1=预计用时
  const analyzingTipIndex = ref(0);
  let analyzingTipTimer = null;

  watch(
    shouldPoll,
    (polling) => {
      if (polling) {
        // 任务运行中，启动 5 秒轮播
        if (!analyzingTipTimer) {
          analyzingTipIndex.value = 0;
          analyzingTipTimer = setInterval(() => {
            analyzingTipIndex.value = analyzingTipIndex.value === 0 ? 1 : 0;
          }, 5000);
        }
      } else {
        // 任务结束，清除轮播
        if (analyzingTipTimer) {
          clearInterval(analyzingTipTimer);
          analyzingTipTimer = null;
        }
        analyzingTipIndex.value = 0;
      }
    },
    { immediate: true }
  );

  onUnmounted(() => {
    if (analyzingTipTimer) {
      clearInterval(analyzingTipTimer);
      analyzingTipTimer = null;
    }
  });

  return { analyzingTipIndex };
}
