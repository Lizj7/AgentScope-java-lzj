import { computed, nextTick, ref, watch } from 'vue';
import { workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import {
  buildTaskStages,
  formatShortTime,
  getCotLiveStatusText,
  isNearBottom,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskDisplay';
import { useMobileElapsedTimer } from '@/pages/FS_riskagent/composables/riskTaskPage/useMobileElapsedTimer';

/**
 * 移动端主对话流子任务卡片视图状态（单一职责）：
 * - 派生实时耗时、归一化阶段列表（含每个阶段 summary）与 CoT 思考块
 * - 管理首页 CoT 折叠态（运行中默认展开，终态默认收起，尊重用户手动切换）
 * - 管理首页阶段 summary 展示区及运行中自动滚底跟随（手动上滑暂停）
 */
export function useSubtaskCardView(props) {
  const { statusText, processTaskEvents } = useTaskDisplay();
  const { elapsedDisplay } = useMobileElapsedTimer(() => props.task);

  const userToggledCot = ref(false);
  const manualCotExpanded = ref(false);
  const stagesExpanded = ref(true);

  const cotScrollRef = ref(null);
  const stagesScrollRef = ref(null);
  const cotPinnedToBottom = ref(true);
  const stagesPinnedToBottom = ref(true);

  const displayStatusText = computed(() => {
    if (props.task?.status === 'queued' && props.queuePosition > 0) {
      return `排队第 ${props.queuePosition} 位`;
    }
    return statusText(props.task?.status);
  });

  const canCancel = computed(() =>
    ['queued', 'running', 'waiting_human'].includes(props.task?.status)
  );

  const stageSteps = computed(() => buildTaskStages(props.task, props.stageNameMap));

  const cotBlocks = computed(() =>
    processTaskEvents(props.task?.events, props.task?.outputText).map((item) => ({
      ...item,
      shortTime: formatShortTime(item.time),
    }))
  );

  const cotLiveStatusText = computed(() =>
    getCotLiveStatusText(props.task, cotBlocks.value)
  );

  const hasCotPanel = computed(
    () =>
      !['queued', 'cancelled'].includes(props.task?.status) &&
      (props.task?.status === 'running' || cotBlocks.value.length > 0)
  );

  const hasStagesPanel = computed(
    () =>
      !['queued', 'cancelled'].includes(props.task?.status) &&
      stageSteps.value.length > 0
  );

  const cotExpanded = computed(() => {
    if (userToggledCot.value) {
      return manualCotExpanded.value;
    }
    return props.task?.status === 'running';
  });

  const errorText = computed(() =>
    props.task?.lastRunError ? workflowErrorText(props.task.lastRunError) : ''
  );

  async function scrollCotToBottom() {
    await nextTick();
    if (cotScrollRef.value) {
      cotScrollRef.value.scrollTop = cotScrollRef.value.scrollHeight;
    }
  }

  async function scrollStagesToBottom() {
    await nextTick();
    if (stagesScrollRef.value) {
      stagesScrollRef.value.scrollTop = stagesScrollRef.value.scrollHeight;
    }
  }

  function onCotScroll() {
    cotPinnedToBottom.value = isNearBottom(cotScrollRef.value);
  }

  function onStagesScroll() {
    stagesPinnedToBottom.value = isNearBottom(stagesScrollRef.value);
  }

  function toggleCot() {
    const next = !cotExpanded.value;
    userToggledCot.value = true;
    manualCotExpanded.value = next;
    if (next) {
      cotPinnedToBottom.value = true;
      scrollCotToBottom();
    }
  }

  function toggleStages() {
    stagesExpanded.value = !stagesExpanded.value;
    if (stagesExpanded.value) {
      stagesPinnedToBottom.value = true;
      scrollStagesToBottom();
    }
  }

  const cotScrollSignature = computed(() => {
    const list = cotBlocks.value;
    const last = list[list.length - 1];
    return `${list.length}:${last?.text?.length || 0}`;
  });

  const stagesScrollSignature = computed(() => {
    const list = stageSteps.value;
    const last = list[list.length - 1];
    return `${list.length}:${props.task?.currentStage || ''}:${last?.status || ''}:${last?.summary?.length || 0}`;
  });

  watch(cotScrollSignature, async () => {
    if (cotExpanded.value && props.task?.status === 'running' && cotPinnedToBottom.value) {
      await scrollCotToBottom();
    }
  });

  watch(stagesScrollSignature, async () => {
    if (
      stagesExpanded.value &&
      props.task?.status === 'running' &&
      stagesPinnedToBottom.value
    ) {
      await scrollStagesToBottom();
    }
  });

  return {
    statusText,
    elapsedDisplay,
    displayStatusText,
    canCancel,
    stageSteps,
    cotBlocks,
    cotLiveStatusText,
    hasCotPanel,
    hasStagesPanel,
    cotExpanded,
    stagesExpanded,
    cotScrollRef,
    stagesScrollRef,
    errorText,
    onCotScroll,
    onStagesScroll,
    toggleCot,
    toggleStages,
  };
}
