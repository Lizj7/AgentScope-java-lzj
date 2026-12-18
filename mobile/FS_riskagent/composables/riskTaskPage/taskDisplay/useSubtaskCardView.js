import { computed, nextTick, ref, watch } from 'vue';
import { workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import {
  buildTaskStages,
  buildTraceSummaryText,
  formatShortTime,
  getTaskStageProgress,
  isNearBottom,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useMobileElapsedTimer } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useMobileElapsedTimer';

const SUCCESS_STATUSES = ['succeeded', 'completed', 'success'];
const TERMINATED_STATUSES = ['cancelled', 'stopped'];

/**
 * 移动端主对话流精简子任务卡片视图状态（单一职责）：
 * - 派生紧凑耗时、阶段进度分数（默认分母 4）、阶段胶囊列表与单行执行过程摘要
 * - 管理思考过程折叠态（默认收起，点击展开后运行中自动滚底，手动上滑暂停）
 */
export function useSubtaskCardView(props) {
  const { statusText, processTaskEvents } = useTaskDisplay();
  const { elapsedDisplay, compactElapsed } = useMobileElapsedTimer(() => props.task);

  // 思考过程默认收起
  const cotExpanded = ref(false);
  const cotScrollRef = ref(null);
  const cotPinnedToBottom = ref(true);

  const isRunning = computed(() => props.task?.status === 'running');
  const isCompleted = computed(() => SUCCESS_STATUSES.includes(props.task?.status));
  const isTerminated = computed(() => TERMINATED_STATUSES.includes(props.task?.status));
  const isWaitingHuman = computed(() => props.task?.status === 'waiting_human');
  const isQueued = computed(() => props.task?.status === 'queued');
  const isFailed = computed(() => props.task?.status === 'failed');

  const displayStatusText = computed(() => {
    if (isQueued.value && props.queuePosition > 0) {
      return `排队第 ${props.queuePosition} 位`;
    }
    if (isTerminated.value) {
      return '已终止';
    }
    return statusText(props.task?.status);
  });

  const canCancel = computed(() =>
    ['queued', 'running', 'waiting_human'].includes(props.task?.status)
  );

  const stageSteps = computed(() => buildTaskStages(props.task, props.stageNameMap));

  const stageProgress = computed(() =>
    getTaskStageProgress(props.task, props.stageNameMap)
  );

  const traceSummaryText = computed(() =>
    buildTraceSummaryText(props.task, props.stageNameMap, props.toolNameMap)
  );

  const cotBlocks = computed(() =>
    processTaskEvents(props.task?.events, props.task?.outputText).map((item) => ({
      ...item,
      shortTime: formatShortTime(item.time),
    }))
  );

  const hasTraceBar = computed(
    () =>
      !isQueued.value &&
      (isRunning.value ||
        isWaitingHuman.value ||
        stageSteps.value.length > 0 ||
        cotBlocks.value.length > 0)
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
    isCompleted,
    isTerminated,
    isWaitingHuman,
    isQueued,
    isFailed,
    elapsedDisplay,
    compactElapsed,
    displayStatusText,
    canCancel,
    stageSteps,
    stageProgress,
    traceSummaryText,
    cotBlocks,
    hasTraceBar,
    cotExpanded,
    cotScrollRef,
    errorText,
    onCotScroll,
    toggleCot,
  };
}
