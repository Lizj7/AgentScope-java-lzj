import { ref, computed } from 'vue';

/**
 * 人工确认抽屉调度管理（单一职责）：
 * - 管理人工确认抽屉开关、待审子任务响应式引用及提交态/错误提示
 */
export function useHumanReviewDrawer({ tasks, handleRespondInteraction }) {
  const reviewVisible = ref(false);
  const reviewTaskId = ref('');
  const reviewSubmitting = ref(false);
  const reviewError = ref('');

  const reviewTask = computed(() => {
    if (!reviewTaskId.value) return null;
    return tasks.value.find((t) => t.id === reviewTaskId.value) || null;
  });

  function openHumanReview(task) {
    if (!task?.id || !task?.pendingInteraction) return;
    reviewTaskId.value = task.id;
    reviewError.value = '';
    reviewVisible.value = true;
  }

  async function submitHumanReview({ task, response }) {
    reviewSubmitting.value = true;
    reviewError.value = '';
    try {
      await handleRespondInteraction(task, response);
      reviewVisible.value = false;
    } catch (err) {
      reviewError.value = `审核提交失败：${err?.message || '请稍后重试'}。已填写内容已保留。`;
    } finally {
      reviewSubmitting.value = false;
    }
  }

  return {
    reviewVisible,
    reviewTask,
    reviewSubmitting,
    reviewError,
    openHumanReview,
    submitHumanReview,
  };
}
