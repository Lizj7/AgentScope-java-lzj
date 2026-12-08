import { ref } from 'vue';

/**
 * 历史对话重命名弹层状态管理（单一职责）：
 * - 管理重命名弹层显隐、目标会话引用、输入框内容与提交派发
 */
export function useRenameModal(emit) {
  const renameVisible = ref(false);
  const renameTarget = ref(null);
  const renameInput = ref('');
  const renameSaving = ref(false);

  const openRenameModal = (item) => {
    renameTarget.value = item;
    renameInput.value = item?.title || '';
    renameVisible.value = true;
  };

  const confirmRename = async () => {
    const title = renameInput.value.trim();
    if (!title || !renameTarget.value) return;
    renameSaving.value = true;
    try {
      emit('rename', { item: renameTarget.value, title });
      renameVisible.value = false;
    } finally {
      renameSaving.value = false;
    }
  };

  return {
    renameVisible,
    renameInput,
    renameSaving,
    openRenameModal,
    confirmRename,
  };
}
