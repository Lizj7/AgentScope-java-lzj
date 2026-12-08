import { computed, onUnmounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchWorkspaceFileBlob, downloadWorkspaceFile } from '@/apis/agent'

function formatFileSize(bytes) {
  if (!bytes || bytes <= 0) {
    return ''
  }
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

function fileBadge(file) {
  const name = (file?.fileName || '').toLowerCase()
  if (file?.category === 'SUPERVISOR_DOC') {
    return { text: '汇总', cls: 'is-sup' }
  }
  if (name.endsWith('.pdf')) {
    return { text: 'PDF', cls: 'is-pdf' }
  }
  if (name.endsWith('.md')) {
    return { text: 'MD', cls: 'is-md' }
  }
  if (name.endsWith('.png') || name.endsWith('.jpg') || name.endsWith('.jpeg')) {
    return { text: '图片', cls: 'is-img' }
  }
  if (name.endsWith('.json') || name.endsWith('.csv') || name.endsWith('.xlsx')) {
    return { text: '数据', cls: 'is-data' }
  }
  return { text: '文本', cls: 'is-txt' }
}

/**
 * 工作区产物筛选、大屏 Blob 预览弹窗与下载（单一职责）：
 * - 管理 当前任务 / 主控汇总 / 全部 作用域严格隔离
 * - 管理按需拉取 Blob、大屏弹框预览、URL.revokeObjectURL 回收与文件下载
 */
export function useWorkspaceFilePreview(props) {
  const workspaceExpanded = ref(true)
  const fileScope = ref('current')
  const previewDialogVisible = ref(false)
  const previewFile = ref(null)
  const previewLoading = ref(false)
  const previewError = ref('')
  const previewKind = ref('')
  const previewText = ref('')
  const previewBlobUrl = ref('')

  let previewSeq = 0

  const currentTaskFiles = computed(() =>
    (props.workspaceFiles ?? []).filter((f) => f.sessionId === props.task?.id)
  )
  const supervisorFiles = computed(() =>
    (props.workspaceFiles ?? []).filter((f) => f.sessionId === 'supervisor')
  )
  const visibleFiles = computed(() => {
    if (fileScope.value === 'supervisor') {
      return supervisorFiles.value
    }
    if (fileScope.value === 'all') {
      return props.workspaceFiles ?? []
    }
    return currentTaskFiles.value
  })
  const showScopeSwitch = computed(
    () =>
      (props.workspaceFiles?.length || 0) > 0 &&
      (props.allTasks.length > 1 || supervisorFiles.value.length > 0)
  )

  function revokePreviewUrl() {
    if (previewBlobUrl.value) {
      URL.revokeObjectURL(previewBlobUrl.value)
      previewBlobUrl.value = ''
    }
  }

  async function openFilePreviewModal(file) {
    if (!file || !props.id) {
      return
    }
    previewFile.value = file
    previewDialogVisible.value = true
    const currentSeq = ++previewSeq
    previewLoading.value = true
    previewError.value = ''
    revokePreviewUrl()
    previewText.value = ''
    previewKind.value = ''
    try {
      const { blob, contentType } = await fetchWorkspaceFileBlob(props.id, file.target)
      if (currentSeq !== previewSeq) {
        return
      }
      const lowerName = (file.fileName || '').toLowerCase()
      const ct = (contentType || '').toLowerCase()
      if (lowerName.endsWith('.pdf') || ct.includes('pdf')) {
        const pdfBlob = new Blob([blob], { type: 'application/pdf' })
        previewBlobUrl.value = URL.createObjectURL(pdfBlob)
        previewKind.value = 'pdf'
      } else if (
        lowerName.endsWith('.png') ||
        lowerName.endsWith('.jpg') ||
        lowerName.endsWith('.jpeg') ||
        ct.startsWith('image/')
      ) {
        previewBlobUrl.value = URL.createObjectURL(blob)
        previewKind.value = 'image'
      } else if (lowerName.endsWith('.md') || ct.includes('markdown')) {
        previewText.value = await blob.text()
        previewKind.value = 'markdown'
      } else if (
        lowerName.endsWith('.txt') ||
        lowerName.endsWith('.json') ||
        lowerName.endsWith('.csv') ||
        ct.startsWith('text/') ||
        ct.includes('json')
      ) {
        const raw = await blob.text()
        previewText.value =
          raw.length > 150000
            ? `${raw.slice(0, 150000)}\n\n...（文件较大，仅展示前 15 万字，完整内容请点击右上角“下载文件”）`
            : raw
        previewKind.value = 'text'
      } else {
        previewKind.value = 'binary'
      }
    } catch (e) {
      if (currentSeq === previewSeq) {
        previewError.value = '文件预览加载失败，可点击右上角“下载文件”查看。'
      }
    } finally {
      if (currentSeq === previewSeq) {
        previewLoading.value = false
      }
    }
  }

  function handlePreviewDialogClosed() {
    previewSeq++
    revokePreviewUrl()
    previewText.value = ''
    previewError.value = ''
    previewKind.value = ''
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
    if (previewBlobUrl.value) {
      window.open(previewBlobUrl.value, '_blank', 'noopener,noreferrer')
    }
  }

  watch(
    () => props.id,
    () => {
      previewDialogVisible.value = false
      revokePreviewUrl()
    }
  )

  watch(
    () => props.task?.id,
    () => {
      fileScope.value = 'current'
    }
  )

  onUnmounted(() => {
    revokePreviewUrl()
  })

  return {
    workspaceExpanded,
    fileScope,
    currentTaskFiles,
    supervisorFiles,
    visibleFiles,
    showScopeSwitch,
    previewDialogVisible,
    previewFile,
    previewLoading,
    previewError,
    previewKind,
    previewText,
    previewBlobUrl,
    formatFileSize,
    fileBadge,
    openFilePreviewModal,
    handlePreviewDialogClosed,
    handleDownloadFile,
    openInNewTab
  }
}
