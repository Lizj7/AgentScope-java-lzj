import { computed, ref, watch } from 'vue';
import {
  useTaskDisplay,
  getTaskScreeningUid,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useMobileElapsedTimer } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useMobileElapsedTimer';

/**
 * 任务工作台抽屉内部视图状态（单一职责）：
 * - 管理抽屉内部 Tab（执行进度 / 工作区产物 / 排查名单）联动
 * - 计算当前选中任务的状态文案、排队位次、耗时、可取消判定与排查名单 uid
 * - 管理抽屉内思考过程展开/收起状态
 */
export function useWorkbenchTaskView(props) {
  const { statusText } = useTaskDisplay();
  const { elapsedDisplay } = useMobileElapsedTimer(() => props.activeTask);
  const innerTab = ref('progress');
  const expandedThoughts = ref({});

  const currentQueuePos = computed(
    () => props.taskMetaMap?.[props.activeTask?.id]?.queuePosition || 0
  );

  const activeStatusLabel = computed(() => {
    if (!props.activeTask) return '';
    if (props.activeTask.status === 'queued' && currentQueuePos.value > 0) {
      return `排队第 ${currentQueuePos.value} 位`;
    }
    return statusText(props.activeTask.status);
  });

  const elapsedText = computed(() => elapsedDisplay.value);

  const canCancelActive = computed(() =>
    ['queued', 'running', 'waiting_human'].includes(props.activeTask?.status)
  );

  const currentScreeningUid = computed(() => getTaskScreeningUid(props.activeTask));

  const workspaceFilesCount = computed(() => (props.workspaceFiles ?? []).length);

  watch(
    () => props.show,
    (isOpen) => {
      if (isOpen) {
        innerTab.value = props.initialTab || 'progress';
      }
    }
  );

  watch(
    () => props.activeTask?.id,
    () => {
      if (innerTab.value === 'screening' && !currentScreeningUid.value) {
        innerTab.value = 'progress';
      }
    }
  );

  function onToggleThoughts(key) {
    const id = props.activeTask?.id || key;
    expandedThoughts.value[id] = !expandedThoughts.value[id];
  }

  return {
    innerTab,
    expandedThoughts,
    currentQueuePos,
    activeStatusLabel,
    elapsedText,
    canCancelActive,
    currentScreeningUid,
    workspaceFilesCount,
    onToggleThoughts,
  };
}
