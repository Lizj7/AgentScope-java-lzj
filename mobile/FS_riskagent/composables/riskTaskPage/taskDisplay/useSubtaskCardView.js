import { computed, nextTick, ref, watch } from 'vue';
import { workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import {
  ACTIVE_TASK_STATUSES,
  SUCCESS_TASK_STATUSES,
  TERMINATED_TASK_STATUSES,
  WAITING_ASYNC_JOB_STATUS,
  extractLatestCotPreview,
  getAsyncJobStatusLabel,
  parseAsyncJobProgress,
} from '@/pages/FS_riskagent/utils/asyncJobUtils';
import {
  buildTaskStages,
  buildTraceSummaryText,
  formatShortTime,
  getCotLiveStatusText,
  getTaskStageProgress,
  isNearBottom,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useMobileElapsedTimer } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useMobileElapsedTimer';

/**
 * 移动端主对话流精简子任务卡片视图状态（单一职责）：
 * - 派生紧凑耗时、阶段进度分数（默认分母 4）、waiting_async_job 异步进度与单行摘要
 * - 管理思考过程折叠态（默认收起，切换任务自动重置，点击展开后运行中自动滚底）
 */
export function useSubtaskCardView(props) {
  const { statusText, processTaskEvents } = useTaskDisplay();
  const { elapsedDisplay, compactElapsed } = useMobileElapsedTimer(() => props.task);

  // 思考过程默认收起
  const cotExpanded = ref(false);
  const cotScrollRef = ref(null);
  const cotPinnedToBottom = ref(true);

  const isWaitingAsyncJob = computed(() => props.task?.status === WAITING_ASYNC_JOB_STATUS);
  const isRunning = computed(() => props.task?.status === 'running');
  const isActiveRunning = computed(() => isRunning.value || isWaitingAsyncJob.value);
  const isCompleted = computed(() => SUCCESS_TASK_STATUSES.includes(props.task?.status));
  const isTerminated = computed(() => TERMINATED_TASK_STATUSES.includes(props.task?.status));
  const isWaitingHuman = computed(() => props.task?.status === 'waiting_human');
  const isQueued = computed(() => props.task?.status === 'queued');
  const isFailed = computed(() => props.task?.status === 'failed');

  const effectiveAsyncJob = computed(() => {
    if (!isWaitingAsyncJob.value) {
      return null;
    }
    return props.activeAsyncJob || props.task?.active_async_job || null;
  });

  const asyncJobProgress = computed(() => parseAsyncJobProgress(effectiveAsyncJob.value));

  const displayStatusText = computed(() => {
    if (isQueued.value && props.queuePosition > 0) {
      return `排队第 ${props.queuePosition} 位`;
    }
    if (isWaitingAsyncJob.value) {
      return getAsyncJobStatusLabel(effectiveAsyncJob.value);
    }
    if (isTerminated.value) {
      return '已终止';
    }
    return statusText(props.task?.status);
  });

  const canCancel = computed(() =>
    ACTIVE_TASK_STATUSES.includes(props.task?.status)
  );

  const stageSteps = computed(() => buildTaskStages(props.task, props.stageNameMap));

  const stageProgress = computed(() =>
    getTaskStageProgress(props.task, props.stageNameMap)
  );

  const traceSummaryText = computed(() => {
    const taskWithJob =
      isWaitingAsyncJob.value && effectiveAsyncJob.value
        ? { ...props.task, active_async_job: effectiveAsyncJob.value }
        : props.task;
    return buildTraceSummaryText(taskWithJob, props.stageNameMap, props.toolNameMap);
  });

  const cotBlocks = computed(() =>
    processTaskEvents(props.task?.events, props.task?.outputText).map((item) => ({
      ...item,
      shortTime: formatShortTime(item.time),
    }))
  );

  const cotPreviewText = computed(() => {
    const liveStatus = isRunning.value ? getCotLiveStatusText(props.task, cotBlocks.value) : '';
    return extractLatestCotPreview(cotBlocks.value, liveStatus, isRunning.value, 28);
  });

  const hasTraceBar = computed(
    () =>
      !isQueued.value &&
      (cotBlocks.value.length > 0 || isRunning.value)
  );

  const errorText = computed(() =>
    props.task?.lastRunError ? workflowErrorText(props.task.lastRunError) : ''
  );

  async function scrollCotToBottom() {
    await nextTick();
    if (cotScrollRef.value) {
      cotScrollRef.value.scrollTop = cotScrollRef.value.scrollHeight;
    }
  }

  function onCotScroll() {
    cotPinnedToBottom.value = isNearBottom(cotScrollRef.value);
  }

  function toggleCot() {
    cotExpanded.value = !cotExpanded.value;
    if (cotExpanded.value) {
      cotPinnedToBottom.value = true;
      scrollCotToBottom();
    }
  }

  watch(
    () => props.task?.id,
    () => {
      cotExpanded.value = false;
      cotPinnedToBottom.value = true;
    }
  );

  const cotScrollSignature = computed(() => {
    const list = cotBlocks.value;
    const last = list[list.length - 1];
    return `${list.length}:${last?.text?.length || 0}`;
  });

  watch(cotScrollSignature, async () => {
    if (cotExpanded.value && isRunning.value && cotPinnedToBottom.value) {
      await scrollCotToBottom();
    }
  });

  return {
    isRunning,
    isWaitingAsyncJob,
    isActiveRunning,
    isCompleted,
    isTerminated,
    isWaitingHuman,
    isQueued,
    isFailed,
    asyncJobProgress,
    elapsedDisplay,
    compactElapsed,
    displayStatusText,
    canCancel,
    stageSteps,
    stageProgress,
    traceSummaryText,
    cotBlocks,
    cotPreviewText,
    hasTraceBar,
    cotExpanded,
    cotScrollRef,
    errorText,
    onCotScroll,
    toggleCot,
  };
}
