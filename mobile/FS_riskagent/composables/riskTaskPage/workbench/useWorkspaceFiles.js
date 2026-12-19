import { computed, ref, watch } from 'vue';

/**
 * 工作区产物列表作用域筛选与徽标分类（单一职责）：
 * - 按 当前任务 / 主控汇总 / 全部 严格隔离筛选工作区文件
 * - 支持外部指定初始作用域与重置信号（例如从卡片「工作产物」进入时聚焦当前任务）
 * - 统一提供文件类型徽标样式
 */
export function useWorkspaceFiles(props) {
  const fileScope = ref(props.initialScope || 'current');

  const currentTaskFiles = computed(() =>
    (props.workspaceFiles ?? []).filter((f) => f.sessionId === props.task?.id)
  );
  const supervisorFiles = computed(() =>
    (props.workspaceFiles ?? []).filter((f) => f.sessionId === 'supervisor')
  );
  const visibleFiles = computed(() => {
    if (fileScope.value === 'supervisor') return supervisorFiles.value;
    if (fileScope.value === 'all') return props.workspaceFiles ?? [];
    return currentTaskFiles.value;
  });

  // 始终允许在有任务或产物时切换 当前任务 / 全部
  const showScopeSwitch = computed(
    () =>
      (props.workspaceFiles?.length || 0) > 0 ||
      (props.allTasks?.length || 0) > 0
  );

  watch(
    () => props.task?.id,
    () => {
      fileScope.value = 'current';
    }
  );

  watch(
    () => props.scopeTick,
    () => {
      if (props.initialScope) {
        fileScope.value = props.initialScope;
      }
    }
  );

  function fileBadge(file) {
    const name = (file?.fileName || '').toLowerCase();
    if (file?.category === 'SUPERVISOR_DOC') return { text: '汇总', cls: 'is-sup' };
    if (name.endsWith('.pdf')) return { text: 'PDF', cls: 'is-pdf' };
    if (name.endsWith('.md')) return { text: 'MD', cls: 'is-md' };
    if (name.endsWith('.png') || name.endsWith('.jpg') || name.endsWith('.jpeg')) {
      return { text: '图片', cls: 'is-img' };
    }
    if (name.endsWith('.xlsx') || name.endsWith('.xls')) {
      return { text: 'Excel', cls: 'is-excel' };
    }
    if (name.endsWith('.json') || name.endsWith('.csv')) {
      return { text: '数据', cls: 'is-data' };
    }
    return { text: '文本', cls: 'is-txt' };
  }

  return {
    fileScope,
    currentTaskFiles,
    supervisorFiles,
    visibleFiles,
    showScopeSwitch,
    fileBadge,
  };
}
