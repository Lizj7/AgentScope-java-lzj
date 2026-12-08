import { ref, computed } from 'vue';

/**
 * 任务工作台抽屉状态管理（单一职责）：
 * - 管理工作台抽屉显隐、初始 Tab 及当前选中子任务 ID
 */
export function useWorkbenchDrawer({ tasks }) {
  const workbenchVisible = ref(false);
  const workbenchInitialTab = ref('progress');
  const selectedTaskId = ref('');

  const activeTask = computed(() => {
    if (selectedTaskId.value) {
      const matched = tasks.value.find((t) => t.id === selectedTaskId.value);
      if (matched) return matched;
    }
    return tasks.value.length > 0 ? tasks.value[tasks.value.length - 1] : null;
  });

  function openWorkbench(task, tab = 'progress') {
    if (task?.id) {
      selectedTaskId.value = task.id;
    }
    workbenchInitialTab.value = tab;
    workbenchVisible.value = true;
  }

  function selectWorkbenchTask(task) {
    if (task?.id) {
      selectedTaskId.value = task.id;
    }
  }

  function resetWorkbenchSelection() {
    selectedTaskId.value = '';
    workbenchVisible.value = false;
  }

  return {
    workbenchVisible,
    workbenchInitialTab,
    selectedTaskId,
    activeTask,
    openWorkbench,
    selectWorkbenchTask,
    resetWorkbenchSelection,
  };
}
