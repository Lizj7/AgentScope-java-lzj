import { alertMessage, modalConfirm } from '@/common/utils/toolJS/messageToast';
import {
  cancelConversationTask,
  retryAgentSession,
  respondHumanInteraction,
} from '@/pages/FS_riskagent/apis/agent';

/**
 * 单个子任务业务操作（单一职责）：
 * - 取消排队 / 停止运行中的子任务
 * - 重试失败的子任务
 * - 提交人工检查点（waiting_human）审核响应
 */
export function useSubtaskActions({ conversation, route, taskBoard, refresh, schedule }) {
  async function handleCancelTask(task) {
    const conversationId = conversation.value?.id || route.query.conversation;
    if (!conversationId || !task?.id) return;
    const isQueued = task.status === 'queued';
    try {
      await modalConfirm({
        title: isQueued ? '取消排队任务' : '停止子任务',
        message: isQueued
          ? `确定要取消排队中的“${task.title || '子任务'}”吗？`
          : `确定要停止正在执行的“${task.title || '子任务'}”吗？`,
        confirmButtonText: '确定',
        cancelButtonText: '取消',
      });
    } catch {
      return;
    }
    try {
      const updatedBoard = await cancelConversationTask(conversationId, task.id);
      if (updatedBoard) {
        taskBoard.value = updatedBoard;
      }
      alertMessage(isQueued ? '已取消排队任务' : '已停止运行中的子任务');
      await refresh();
    } catch (err) {
      console.error('取消/停止子任务失败:', err);
      alertMessage(err?.message || '操作失败，请稍后重试');
    }
  }

  async function handleRetryTask(task) {
    if (!task?.id) return;
    try {
      await retryAgentSession(task.id);
      alertMessage('已提交子任务重试');
      await refresh();
      schedule();
    } catch (err) {
      console.error('重试子任务失败:', err);
      alertMessage(err?.message || '重试任务失败');
    }
  }

  async function handleRespondInteraction(task, responsePayload) {
    if (!task?.id || !task?.pendingInteraction?.id) {
      throw new Error('当前人工审核信息已失效，请刷新重试');
    }
    await respondHumanInteraction(
      task.id,
      task.pendingInteraction.id,
      responsePayload
    );
    alertMessage('人工确认已提交，任务将继续执行');
    await refresh();
    schedule();
  }

  return {
    handleCancelTask,
    handleRetryTask,
    handleRespondInteraction,
  };
}
