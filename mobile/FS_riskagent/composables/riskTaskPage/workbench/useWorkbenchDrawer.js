import { ref, computed } from 'vue';

/**
 * 移动端任务工作台多视图导航状态（单一职责）：
 * - 管理「进度概览页 (overview)」与「子标题执行进度页 (progress)」两层全屏视图的显隐与返回路径
 * - 维护当前选中的子任务 ID 及工作区产物默认筛选范围
 */
export function useWorkbenchDrawer({ tasks }) {
  // 进度概览页（图2）显隐
  const overviewVisible = ref(false);
  // 子标题执行进度页（图3）显隐
  const progressVisible = ref(false);
  // 进入执行进度页的来源（'chat' | 'overview'），用于点击左上角返回时精确回到上一层
  const progressReturnTo = ref('chat');
  // 进度概览页底部产物的初始筛选作用域（'current' | 'all'）
  const overviewFileScope = ref('current');
  // 触发工作区产物作用域重置的递增信号
  const overviewScopeTick = ref(0);
  // 当前选中的子任务 ID
  const selectedTaskId = ref('');

  const activeTask = computed(() => {
    if (selectedTaskId.value) {
      const matched = tasks.value.find((t) => t.id === selectedTaskId.value);
      if (matched) return matched;
    }
    return tasks.value.length > 0 ? tasks.value[tasks.value.length - 1] : null;
  });

  // 打开进度概览页（从顶栏「进入工作台」或卡片「工作产物」进入）
  function openOverview(task = null, scope = 'current') {
    if (task?.id) {
      selectedTaskId.value = task.id;
    }
    overviewFileScope.value = scope;
    overviewScopeTick.value += 1;
    progressVisible.value = false;
    overviewVisible.value = true;
  }

  // 打开子标题执行进度页（从主对话卡片「阶段X/4」或进度概览页「执行阶段X/4 / 执行查看」进入）
  function openTaskProgress(task, from = 'chat') {
    if (task?.id) {
      selectedTaskId.value = task.id;
    }
    progressReturnTo.value = from;
    progressVisible.value = true;
  }

  function closeOverview() {
    overviewVisible.value = false;
  }

  function closeTaskProgress() {
    progressVisible.value = false;
    if (progressReturnTo.value === 'overview') {
      overviewVisible.value = true;
    }
  }

  function selectWorkbenchTask(task) {
    if (task?.id) {
      selectedTaskId.value = task.id;
    }
  }

  function resetWorkbenchSelection() {
    selectedTaskId.value = '';
    overviewVisible.value = false;
    progressVisible.value = false;
    progressReturnTo.value = 'chat';
  }

  return {
    overviewVisible,
    progressVisible,
    progressReturnTo,
    overviewFileScope,
    overviewScopeTick,
    selectedTaskId,
    activeTask,
    openOverview,
    openTaskProgress,
    closeOverview,
    closeTaskProgress,
    selectWorkbenchTask,
    resetWorkbenchSelection,
  };
}
