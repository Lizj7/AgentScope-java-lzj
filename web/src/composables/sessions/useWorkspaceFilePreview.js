import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchWorkspaceFilePreviewUrl, downloadWorkspaceFile } from '@/apis/agent'
import { formatFileSize, fileBadge } from '@/utils/fileHelper'
import { getTaskBoardCategory } from './sessionTaskUtils'

/**
 * 工作区产物筛选、预览弹窗与下载（单一职责）：
 * - 管理 当前任务 / 主控汇总 / 全部 作用域严格隔离
 * - 调用后端获取预览地址后直接在弹窗内以 iframe 展示，支持文件下载
 */
export function useWorkspaceFilePreview(props) {
  const workspaceExpanded = ref(true)
  const fileScope = ref('current')
  const previewDialogVisible = ref(false)
  const previewFile = ref(null)
  const previewLoading = ref(false)
  const previewError = ref('')
  const previewUrl = ref('')

  // 看板与文件清单独立刷新，旧清单中的未完成任务文件不能进入计数、预览或邮件。
  const availableFiles = computed(() => {
    const completed = new Set(
      props.allTasks.filter((task) => getTaskBoardCategory(task.status) === 'succeeded')
        .map((task) => task.id)
    )
    return props.workspaceFiles.filter((file) =>
      file.sessionId === 'supervisor' || completed.has(file.sessionId)
    )
  })
  const currentTaskFiles = computed(() =>
    availableFiles.value.filter((f) => f.sessionId === props.task?.id)
  )
  const supervisorFiles = computed(() =>
    availableFiles.value.filter((f) => f.sessionId === 'supervisor')
  )
  const visibleFiles = computed(() => {
    if (fileScope.value === 'supervisor') {
      return supervisorFiles.value
    }
    if (fileScope.value === 'all') {
      return availableFiles.value
    }
    return currentTaskFiles.value
  })
  const showScopeSwitch = computed(
    () =>
      availableFiles.value.length > 0 &&
      (props.allTasks.length > 1 || supervisorFiles.value.length > 0)
  )

  async function openFilePreviewModal(file) {
    if (!file || !props.id) {
      return
    }
    previewFile.value = file
    previewDialogVisible.value = true
    previewLoading.value = true
    previewError.value = ''
    previewUrl.value = ''
    try {
      const res = await fetchWorkspaceFilePreviewUrl({
        conversationId: props.id,
        target: file.target,
        sessionId: file.sessionId,
      })
      const url = res?.result
      if (!url) {
        previewError.value = '获取预览地址失败，可点击右上角"下载文件"查看。'
        return
      }
      previewUrl.value = url
    } catch (e) {
      previewError.value = '文件预览加载失败，可点击右上角"下载文件"查看。'
    } finally {
      previewLoading.value = false
    }
  }

  function handlePreviewDialogClosed() {
    previewUrl.value = ''
    previewError.value = ''
  }

  function handleDownloadFile(file) {
    if (!props.id || !file?.target) {
      return
    }
    downloadWorkspaceFile(props.id, file.target).catch(() => {
      ElMessage.error('下载产物文件失败')
    })
  }

  function openInNewTab() {
    if (previewUrl.value) {
      window.open(previewUrl.value, '_blank', 'noopener,noreferrer')
    }
  }

  watch(
    () => props.id,
    () => {
      previewDialogVisible.value = false
      previewUrl.value = ''
    }
  )

  watch(
    () => props.task?.id,
    () => {
      fileScope.value = 'current'
    }
  )

  return {
    workspaceExpanded,
    fileScope,
    availableFiles,
    currentTaskFiles,
    supervisorFiles,
    visibleFiles,
    showScopeSwitch,
    previewDialogVisible,
    previewFile,
    previewLoading,
    previewError,
    previewUrl,
    formatFileSize,
    fileBadge,
    openFilePreviewModal,
    handlePreviewDialogClosed,
    handleDownloadFile,
    openInNewTab
  }
}
