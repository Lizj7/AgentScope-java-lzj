<script setup>
import { computed, nextTick, ref, watch, onMounted, onUnmounted } from 'vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { latestStageResults, stageLabel } from '@/utils/display'
import {
  listUidsByConversation,
  msgPushUsers,
  searchOperList,
  fetchWorkspaceFileBlob,
  downloadWorkspaceFile
} from "@/apis/agent";
import { Loading } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';

const props = defineProps({
  task: {
    type: Object,
    required: true
  },
  allTasks: {
    type: Array,
    default: () => []
  },
  taskMetaMap: {
    type: Object,
    default: () => ({})
  },
  workspaceFiles: {
    type: Array,
    default: () => []
  },
  toolNameMap: {
    type: Object,
    default: () => ({})
  },
  stageNameMap: {
    type: Object,
    default: () => ({})
  },
  id: {
    type: String
  },
  collapsed: {
    type: Boolean,
    default: false
  }
})
const emit = defineEmits(['toggle-collapse', 'select-task', 'cancel-task'])

const conversationList = ref([])
const pushDialogVisible = ref(false)
const formSearch = ref({ operNo: '' })
const searchOption = ref([])
const selectedTags = ref([])
const pushTableRef = ref(null)

// 板块折叠控制
const stagesExpanded = ref(true)
const cotExpanded = ref(true)
const workspaceExpanded = ref(true)
const cotScrollRef = ref(null)

// 工作区文件筛选 & 弹窗预览状态（按需加载，点击后大屏弹框展示）
const fileScope = ref('current') // 'current' | 'supervisor' | 'all'
const previewDialogVisible = ref(false)
const previewFile = ref(null)
const previewLoading = ref(false)
const previewError = ref('')
const previewKind = ref('') // 'pdf' | 'markdown' | 'text' | 'image' | 'binary'
const previewText = ref('')
const previewBlobUrl = ref('')

const doneStatuses = ['succeeded', 'failed', 'stopped', 'cancelled', 'interrupted']
const elapsedDisplay = ref('')
const startTime = ref(null)

const labels = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
  waiting_human: '待确认',
  failed: '执行失败',
  pending: '等待执行',
  interrupted: '已中断',
  stopped: '已暂停',
  cancelled: '已取消',
  completed: '已完成',
  success: '已完成'
}

const formatElapsed = (ms) => {
  const totalSec = Math.floor(Math.max(0, ms) / 1000)
  const h = Math.floor(totalSec / 3600)
  const m = Math.floor((totalSec % 3600) / 60)
  const s = totalSec % 60
  const pad = (n) => String(n).padStart(2, '0')
  return h > 0 ? `${pad(h)}h${pad(m)}m${pad(s)}s` : `${pad(m)}m${pad(s)}s`
}

const formatFileSize = (bytes) => {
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

const calcElapsed = () => (startTime.value ? formatElapsed(Date.now() - startTime.value) : '')

const currentQueuePos = computed(() => props.taskMetaMap?.[props.task?.id]?.queuePosition || 0)
const canCancelActive = computed(() =>
  ['queued', 'running', 'waiting_human'].includes(props.task?.status)
)

const stages = computed(() => {
  const results = latestStageResults(props.task.stageResults ?? []).map(item => ({
    code: item.stageCode,
    name: props.stageNameMap[item.stageCode] || item.stageName || stageLabel(item.stageCode),
    status: item.stageCode === props.task.currentStage ? props.task.status : item.status,
    summary: item.summary,
    time: item.createdAtStr,
    runId: item.runId
  }))
  if (props.task.currentStage && !results.some(item => item.code === props.task.currentStage)) {
    results.push({
      code: props.task.currentStage,
      name: props.stageNameMap[props.task.currentStage] || stageLabel(props.task.currentStage),
      status: props.task.status
    })
  }
  return results
})

/**
 * 提炼过滤后的模型关键思考文本（CoT：THINKING_BLOCK_DELTA / TEXT_BLOCK_DELTA），
 * 不再罗列大量重复的工具调用卡片，保持思考区纯粹易读。
 */
const cotTextBlocks = computed(() => {
  const result = []
  const textBlocks = new Map()
  const outputTrimmed = (props.task?.outputText || '').trim()

  for (const event of props.task?.events ?? []) {
    if (!['THINKING_BLOCK_DELTA', 'TEXT_BLOCK_DELTA'].includes(event?.eventType)) {
      continue
    }
    const payload = event.payloadJson ?? {}
    const chunk = payload.text ?? ''
    if (!chunk) {
      continue
    }
    const key = `${event.eventType}:${event.runId}:${payload.reply_id}:${payload.block_id}`
    if (!textBlocks.has(key)) {
      const entry = {
        id: event.id || key,
        isThinking: event.eventType === 'THINKING_BLOCK_DELTA',
        text: chunk,
        time: event.createdAtStr || ''
      }
      textBlocks.set(key, entry)
      result.push(entry)
    } else {
      textBlocks.get(key).text += chunk
    }
  }

  return result.filter(item => {
    const clean = item.text.trim()
    return clean.length >= 4 && (!outputTrimmed || clean !== outputTrimmed)
  })
})

/** 仅在任务运行中时提取当前正在执行中的工具名作为单行实时状态提示。 */
const activeRunningTool = computed(() => {
  if (props.task?.status !== 'running') {
    return ''
  }
  const states = new Map()
  for (const event of props.task?.events ?? []) {
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event?.eventType)) {
      continue
    }
    const payload = event.payloadJson ?? {}
    const key = `${event.runId}:${payload.tool_call_id}`
    const name = props.toolNameMap[payload.tool_name] || payload.tool_name || ''
    if (event.eventType === 'TOOL_CALL_START' && name) {
      states.set(key, { name, running: true })
    } else if (event.eventType === 'TOOL_RESULT_END' && states.has(key)) {
      states.get(key).running = false
    }
  }
  for (const item of [...states.values()].reverse()) {
    if (item.running) {
      return item.name
    }
  }
  return ''
})

const currentTaskFiles = computed(() =>
  (props.workspaceFiles ?? []).filter(f => f.sessionId === props.task?.id)
)
const supervisorFiles = computed(() =>
  (props.workspaceFiles ?? []).filter(f => f.sessionId === 'supervisor')
)
const visibleFiles = computed(() => {
  if (fileScope.value === 'supervisor') {
    return supervisorFiles.value
  }
  if (fileScope.value === 'all') {
    return props.workspaceFiles ?? []
  }
  // 严格隔离：当前任务视图仅展示所选任务自身 output/ 下的产物，不回退混入其他任务的产物
  return currentTaskFiles.value
})

const showScopeSwitch = computed(
  () =>
    (props.workspaceFiles?.length || 0) > 0 &&
    (props.allTasks.length > 1 || supervisorFiles.value.length > 0)
)

const fileBadge = (file) => {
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

const revokePreviewUrl = () => {
  if (previewBlobUrl.value) {
    URL.revokeObjectURL(previewBlobUrl.value)
    previewBlobUrl.value = ''
  }
}

let previewSeq = 0
const openFilePreviewModal = async (file) => {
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

const handlePreviewDialogClosed = () => {
  previewSeq++
  revokePreviewUrl()
  previewText.value = ''
  previewError.value = ''
  previewKind.value = ''
}

const handleDownloadFile = (file) => {
  if (!props.id || !file?.target) {
    return
  }
  downloadWorkspaceFile(props.id, file.target).catch(() => {
    ElMessage.error('下载产物文件失败')
  })
}

const openInNewTab = () => {
  if (previewBlobUrl.value) {
    window.open(previewBlobUrl.value, '_blank', 'noopener,noreferrer')
  }
}

const getlistUidsData = async () => {
  if (!props.id) {
    return
  }
  try {
    const res = await listUidsByConversation({ conversationId: props.id })
    conversationList.value = res?.result || []
  } catch (e) {
    conversationList.value = []
  }
}

// 推送弹窗逻辑
const onOperSelect = (operNo) => {
  if (!operNo) {
    return
  }
  const item = searchOption.value.find((v) => v.operNo === operNo)
  if (item && !selectedTags.value.some((t) => t.operNo === operNo)) {
    selectedTags.value.push({ operNo: item.operNo, label: `${item.operName}-${item.operNo}` })
  }
  formSearch.value.operNo = ''
}
const removeTag = (operNo) => {
  selectedTags.value = selectedTags.value.filter((t) => t.operNo !== operNo)
}
const remoteMethod = (query) => {
  if (query !== '') {
    searchOperList({ keyword: query }).then((res) => {
      searchOption.value = res.success ? res.result : []
    })
  } else {
    searchOption.value = []
  }
}
const handlePushConfirm = () => {
  const selectedRows = pushTableRef.value?.getSelectionRows() || []
  if (selectedRows.length !== 1) {
    ElMessage.warning('请选择一个名单推送')
    return
  }
  const operNos = selectedTags.value.map((t) => t.operNo)
  if (!operNos.length) {
    ElMessage.warning('请选择操作员')
    return
  }
  const row = selectedRows[0]
  msgPushUsers({ uid: row.uid, title: row.title, operNos }).then((res) => {
    if (res.success) {
      ElMessage.success('推送成功')
      selectedTags.value = []
      pushDialogVisible.value = false
    }
  })
}

let elapsedTimer = null
const startElapsedTimer = () => {
  if (elapsedTimer) {
    return
  }
  elapsedDisplay.value = calcElapsed()
  elapsedTimer = setInterval(() => {
    elapsedDisplay.value = calcElapsed()
  }, 1000)
}
const stopElapsedTimer = () => {
  if (elapsedTimer) {
    clearInterval(elapsedTimer)
    elapsedTimer = null
  }
}

onMounted(() => {
  getlistUidsData()
})
onUnmounted(() => {
  stopElapsedTimer()
  revokePreviewUrl()
})

watch(() => props.id, () => {
  previewDialogVisible.value = false
  revokePreviewUrl()
  getlistUidsData()
})

watch(() => props.task?.id, () => {
  fileScope.value = 'current'
})

// 运行中收到新 CoT 思考文本时平滑跟随滚到底部
watch(
  () => cotTextBlocks.value.length,
  async () => {
    if (props.task?.status === 'running' && cotExpanded.value) {
      await nextTick()
      if (cotScrollRef.value) {
        cotScrollRef.value.scrollTop = cotScrollRef.value.scrollHeight
      }
    }
  }
)

watch(
  () => props.task,
  (newTask, oldTask) => {
    const created = newTask?.startedAtStr || newTask?.createdAtStr || newTask?.createdAt
    if (created) {
      const ts = new Date(created).getTime()
      startTime.value = Number.isNaN(ts) ? null : ts
    } else {
      startTime.value = null
    }
    if (doneStatuses.includes(newTask?.status) || newTask?.status === 'queued') {
      if (['succeeded', 'stopped'].includes(newTask?.status) && oldTask?.status && oldTask.status !== newTask.status) {
        getlistUidsData()
      }
      const finished = newTask?.finishedAtStr || newTask?.finishedAt
      if (finished && startTime.value && newTask?.status !== 'queued') {
        const endTs = new Date(finished).getTime()
        if (!Number.isNaN(endTs)) {
          elapsedDisplay.value = formatElapsed(endTs - startTime.value)
        }
      } else if (newTask?.status === 'queued') {
        elapsedDisplay.value = ''
      }
      stopElapsedTimer()
    } else {
      startElapsedTimer()
    }
  },
  { immediate: true, deep: true }
)
</script>

<template>
  <div class="workbench-outer" :class="{ 'is-collapsed': collapsed }">
    <aside class="workbench-shell" aria-label="子任务工作台">
      <!-- 1. 固定顶栏：状态、耗时、并发子任务切换 -->
      <header class="workbench-header">
        <div class="workbench-title-row">
          <div class="workbench-title-left">
            <strong class="workbench-heading">任务工作台</strong>
            <span class="wb-status-pill" :class="`is-${task.status}`">
              <el-icon v-if="task.status === 'running'" class="is-loading" :size="12">
                <Loading />
              </el-icon>
              <template v-if="task.status === 'queued' && currentQueuePos > 0">
                排队第 {{ currentQueuePos }} 位
              </template>
              <template v-else>{{ labels[task.status] || task.status }}</template>
            </span>
            <span v-if="elapsedDisplay" class="wb-elapsed">耗时 {{ elapsedDisplay }}</span>
          </div>
          <div class="workbench-title-actions">
            <button
              v-if="canCancelActive"
              type="button"
              class="wb-action-btn is-danger"
              @click="emit('cancel-task', task)"
            >
              {{ task.status === 'queued' ? '取消排队' : '停止任务' }}
            </button>
          </div>
        </div>

        <!-- 并发子任务快速切换栏 -->
        <div v-if="allTasks.length > 0" class="wb-task-switcher" aria-label="子任务切换">
          <button
            v-for="(item, idx) in allTasks"
            :key="item.id"
            type="button"
            class="wb-task-chip"
            :class="[`is-${item.status}`, { active: item.id === task.id }]"
            :title="item.title || item.id"
            @click="emit('select-task', item)"
          >
            <span class="wb-dot" :class="`dot-${item.status}`" />
            <span class="wb-chip-text">{{ item.title || `任务 ${idx + 1}` }}</span>
            <span
              v-if="item.status === 'queued' && taskMetaMap[item.id]?.queuePosition"
              class="wb-chip-pos"
            >
              #{{ taskMetaMap[item.id].queuePosition }}
            </span>
          </button>
        </div>
      </header>

      <!-- 2. 主体滚动区：执行阶段 + 关键思考轨迹(CoT) + 紧凑工作区产物列表(点击弹框预览) -->
      <div class="workbench-body">
        <!-- 板块一：工作区产物（紧凑文件行，点击后大屏弹窗预览，不再硬塞 iframe） -->
        <section class="wb-section">
          <div class="wb-section-head">
            <h3>
              工作区产物
              <span v-if="visibleFiles.length" class="wb-count-pill">{{ visibleFiles.length }}</span>
            </h3>
            <div class="wb-head-actions">
              <div v-if="showScopeSwitch" class="wb-scope-switch">
                <button type="button" :class="{ active: fileScope === 'current' }" @click="fileScope = 'current'">
                  当前任务 ({{ currentTaskFiles.length }})
                </button>
                <button
                  v-if="supervisorFiles.length > 0"
                  type="button"
                  :class="{ active: fileScope === 'supervisor' }"
                  @click="fileScope = 'supervisor'"
                >
                  主控汇总 ({{ supervisorFiles.length }})
                </button>
                <button type="button" :class="{ active: fileScope === 'all' }" @click="fileScope = 'all'">
                  全部 ({{ workspaceFiles.length }})
                </button>
              </div>
              <button
                v-if="conversationList.length"
                type="button"
                class="wb-link-btn"
                @click="pushDialogVisible = true"
              >
                推送
              </button>
              <button type="button" class="wb-link-btn" @click="workspaceExpanded = !workspaceExpanded">
                {{ workspaceExpanded ? '收起' : '展开' }}
              </button>
            </div>
          </div>

          <div v-show="workspaceExpanded">
            <div v-if="!visibleFiles.length" class="wb-empty-state">
              {{
                ['running', 'queued', 'waiting_human'].includes(task.status)
                  ? '任务分析产物（如 PDF 报告、Markdown 文档等）生成后将出现在此，点击可弹框预览。'
                  : '当前任务工作区暂无产物文件。'
              }}
            </div>
            <div v-else class="wb-file-rows" aria-label="工作区产物列表">
              <div
                v-for="file in visibleFiles"
                :key="file.target"
                class="wb-file-row"
                @click="openFilePreviewModal(file)"
              >
                <div class="wb-file-row-left">
                  <span class="wb-file-badge" :class="fileBadge(file).cls">
                    {{ fileBadge(file).text }}
                  </span>
                  <span class="wb-file-name" :title="file.fileName">{{ file.fileName }}</span>
                  <span v-if="file.sizeBytes" class="wb-file-size">{{ formatFileSize(file.sizeBytes) }}</span>
                </div>
                <div class="wb-file-row-actions" @click.stop>
                  <button type="button" class="wb-row-btn is-primary" @click="openFilePreviewModal(file)">
                    预览
                  </button>
                  <button type="button" class="wb-row-btn" @click="handleDownloadFile(file)">
                    下载
                  </button>
                </div>
              </div>
            </div>
          </div>
        </section>

        <!-- 板块二：执行阶段 -->
        <section class="wb-section">
          <div class="wb-section-head">
            <h3>
              执行阶段
              <span class="wb-count-pill">{{ stages.length }}</span>
            </h3>
            <button type="button" class="wb-link-btn" @click="stagesExpanded = !stagesExpanded">
              {{ stagesExpanded ? '收起' : '展开' }}
            </button>
          </div>

          <div v-show="stagesExpanded" class="wb-stages-list">
            <div v-if="task.status === 'queued'" class="wb-empty-state is-warn">
              任务排队等待执行{{ currentQueuePos > 0 ? `（当前第 ${currentQueuePos} 位）` : '' }}，空出并发槽位后将自动启动。
            </div>
            <div v-else-if="task.status === 'cancelled'" class="wb-empty-state">
              该子任务已取消。
            </div>
            <div v-else-if="!stages.length && task.status === 'running'" class="wb-empty-state">
              <el-icon class="is-loading" :size="15"><Loading /></el-icon>
              <span>正在初始化子智能体并准备首阶段分析...</span>
            </div>

            <article
              v-for="stage in stages"
              :key="stage.code + '-' + stage.runId"
              class="wb-stage-card"
              :class="`stage-${stage.status}`"
            >
              <header class="wb-stage-head">
                <div class="wb-stage-title">
                  <span class="wb-stage-dot" :class="`dot-${stage.status}`" />
                  <strong :title="stage.name">{{ stage.name }}</strong>
                </div>
                <div class="wb-stage-right">
                  <time v-if="stage.time">{{ stage.time }}</time>
                  <span class="wb-stage-state" :class="`is-${stage.status}`">
                    {{ labels[stage.status] || stage.status }}
                  </span>
                </div>
              </header>
              <div class="wb-stage-summary">
                <MarkdownContent
                  v-if="stage.summary"
                  class="wb-md-compact"
                  :content="stage.summary"
                />
                <p v-else class="wb-muted-text">
                  {{
                    stage.status === 'waiting_human'
                      ? '等待人工确认排查范围后继续执行'
                      : stage.status === 'running'
                        ? '正在执行本阶段分析...'
                        : labels[stage.status] || stage.status
                  }}
                </p>
              </div>
            </article>
          </div>
        </section>

        <!-- 板块三：模型思考过程（仅过滤并展示关键 CoT 文本，不再堆砌工具清单） -->
        <section v-if="cotTextBlocks.length || task.status === 'running'" class="wb-section">
          <div class="wb-section-head">
            <h3>
              模型思考过程
              <span class="wb-count-pill">{{ cotTextBlocks.length }}</span>
            </h3>
            <button type="button" class="wb-link-btn" @click="cotExpanded = !cotExpanded">
              {{ cotExpanded ? '收起' : '展开' }}
            </button>
          </div>

          <div v-show="cotExpanded" ref="cotScrollRef" class="wb-cot-stream">
            <div v-if="!cotTextBlocks.length && task.status === 'running'" class="wb-empty-state">
              <el-icon class="is-loading" :size="14"><Loading /></el-icon>
              <span>{{ activeRunningTool ? `正在调用 ${activeRunningTool}，等待模型输出下一步思考...` : '模型正在思考分析...' }}</span>
            </div>
            <div v-for="entry in cotTextBlocks" :key="entry.id" class="wb-cot-text">
              <div class="wb-cot-meta">
                <span class="wb-cot-tag" :class="{ 'is-think': entry.isThinking }">
                  {{ entry.isThinking ? '推理' : '说明' }}
                </span>
                <time v-if="entry.time">{{ entry.time }}</time>
              </div>
              <MarkdownContent class="wb-cot-md" :content="entry.text" />
            </div>
            <div v-if="cotTextBlocks.length && activeRunningTool" class="wb-cot-live-hint">
              <el-icon class="is-loading" :size="12"><Loading /></el-icon>
              <span>正在执行：{{ activeRunningTool }}…</span>
            </div>
          </div>
        </section>
      </div>
    </aside>
  </div>

  <!-- 产物大屏预览弹窗（点击工作区 PDF / Markdown / TXT / 图片触发） -->
  <el-dialog
    v-model="previewDialogVisible"
    width="82%"
    top="4vh"
    append-to-body
    destroy-on-close
    class="wb-preview-dialog"
    @closed="handlePreviewDialogClosed"
  >
    <template #header>
      <div class="wb-dialog-header">
        <div class="wb-dialog-title-group">
          <span v-if="previewFile" class="wb-file-badge" :class="fileBadge(previewFile).cls">
            {{ fileBadge(previewFile).text }}
          </span>
          <strong class="wb-dialog-filename" :title="previewFile?.fileName">
            {{ previewFile?.fileName || '产物预览' }}
          </strong>
          <span v-if="previewFile?.sizeBytes" class="wb-file-size">
            {{ formatFileSize(previewFile.sizeBytes) }}
          </span>
        </div>
        <div class="wb-dialog-actions">
          <button
            v-if="previewKind === 'pdf' || previewKind === 'image'"
            type="button"
            class="wb-row-btn"
            @click="openInNewTab"
          >
            新窗口打开
          </button>
          <button
            v-if="previewFile"
            type="button"
            class="wb-row-btn is-primary"
            @click="handleDownloadFile(previewFile)"
          >
            下载文件
          </button>
        </div>
      </div>
    </template>

    <div class="wb-dialog-body">
      <div v-if="previewLoading" class="wb-dialog-loading">
        <el-icon class="is-loading" :size="20"><Loading /></el-icon>
        <span>正在加载产物内容...</span>
      </div>
      <div v-else-if="previewError" class="wb-dialog-loading">
        {{ previewError }}
      </div>
      <iframe
        v-else-if="previewKind === 'pdf' && previewBlobUrl"
        class="wb-dialog-pdf-frame"
        :src="previewBlobUrl"
        :title="previewFile?.fileName"
      />
      <div v-else-if="previewKind === 'markdown'" class="wb-dialog-md">
        <MarkdownContent :content="previewText" />
      </div>
      <div v-else-if="previewKind === 'image' && previewBlobUrl" class="wb-dialog-img">
        <img :src="previewBlobUrl" :alt="previewFile?.fileName" />
      </div>
      <pre v-else-if="previewKind === 'text'" class="wb-dialog-text">{{ previewText }}</pre>
      <div v-else class="wb-dialog-loading">
        该文件格式暂不支持在线预览，请点击右上角“下载文件”查看。
      </div>
    </div>
  </el-dialog>

  <!-- 推送名单弹窗 -->
  <el-dialog v-model="pushDialogVisible" title="推送排查名单" width="600px" append-to-body draggable>
    <div style="display: flex; align-items: center; margin-bottom: 12px">
      <label style="margin-right: 5px">操作员：</label>
      <HzSelect
        v-model="formSearch.operNo"
        style="width: 300px"
        placeholder="请输入操作员或编号"
        remote
        filterable
        clearable
        :remote-method="remoteMethod"
        @change="onOperSelect"
      >
        <HzOption
          v-for="v in searchOption"
          :key="v.operNo"
          :label="v.operName + '-' + v.operNo"
          :value="v.operNo"
        />
      </HzSelect>
    </div>
    <div v-if="selectedTags.length" style="margin-bottom: 12px; display: flex; flex-wrap: wrap; gap: 8px;">
      <el-tag
        v-for="tag in selectedTags"
        :key="tag.operNo"
        closable
        style="margin: 0 5px 3px 0"
        @close="removeTag(tag.operNo)"
      >
        {{ tag.label }}
      </el-tag>
    </div>
    <HzTable ref="pushTableRef" :data="conversationList" border style="width: 100%">
      <HzTableColumn type="selection" width="55" />
      <HzTableColumn prop="title" label="任务名称" />
    </HzTable>
    <template #footer>
      <div style="display: flex; justify-content: flex-end">
        <el-button @click="pushDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handlePushConfirm">确定</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.workbench-outer {
  height: 100%;
  min-height: 0;
  overflow: hidden;
  transition: opacity 0.28s ease;

  &.is-collapsed {
    opacity: 0;
    pointer-events: none;
  }
}

.workbench-shell {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: #ffffff;
  border: 1px solid #e6edf7;
  border-radius: 12px;
  overflow: hidden;
}

.workbench-header {
  flex-shrink: 0;
  padding: 13px 18px 12px;
  border-bottom: 1px solid #edf2f8;
  background: #ffffff;
}

.workbench-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.workbench-title-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.workbench-heading {
  font-size: 17px;
  line-height: 1.35;
  font-weight: 600;
  color: #162338;
  white-space: nowrap;
}

.wb-elapsed {
  font-size: 12px;
  color: #7c8da6;
  white-space: nowrap;
}

.wb-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  white-space: nowrap;

  &.is-running { background: #e8f3ff; color: #1d6fe2; }
  &.is-queued { background: #fff7e6; color: #d46b08; }
  &.is-waiting_human { background: #fff1e6; color: #cf5614; }
  &.is-succeeded { background: #eaf8f0; color: #1a8a4b; }
  &.is-failed { background: #fff0f0; color: #cf2a2a; }
  &.is-cancelled, &.is-stopped { background: #f2f4f7; color: #6b778c; }
}

.wb-action-btn {
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 6px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #3a5270;
  cursor: pointer;

  &.is-danger {
    border-color: #f4d0d0;
    color: #c73c3c;
    &:hover { background: #fff4f4; border-color: #e06c6c; }
  }
}

.wb-task-switcher {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}

.wb-task-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 220px;
  padding: 4px 10px;
  border-radius: 8px;
  border: 1px solid #e2eaf5;
  background: #f9fbfe;
  color: #3f5571;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.15s;

  &:hover { border-color: #4b8bff; color: #1659c7; }
  &.active {
    background: #edf4ff;
    border-color: #3b7eff;
    color: #1659c7;
    font-weight: 600;
  }
}

.wb-chip-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-chip-pos {
  font-size: 11px;
  color: #d46b08;
  font-weight: 600;
}

.wb-dot,
.wb-stage-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running { background: #2678f3; }
  &.dot-queued { background: #e68a00; }
  &.dot-waiting_human { background: #ef6c00; }
  &.dot-succeeded { background: #1ea85a; }
  &.dot-failed { background: #df3232; }
}

.workbench-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-section {
  border: 1px solid #edf2f8;
  border-radius: 10px;
  background: #ffffff;
  padding: 12px 14px;
}

.wb-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;

  h3 {
    margin: 0;
    font-size: 14px;
    font-weight: 600;
    color: #1e2e42;
    display: flex;
    align-items: center;
    gap: 6px;
    white-space: nowrap;
  }
}

.wb-count-pill {
  font-size: 11px;
  font-weight: 500;
  padding: 1px 7px;
  border-radius: 999px;
  background: #f0f4fa;
  color: #516680;
}

.wb-head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.wb-scope-switch {
  display: inline-flex;
  background: #f3f6fb;
  padding: 2px;
  border-radius: 6px;
  gap: 2px;

  button {
    border: 0;
    background: transparent;
    color: #5b708b;
    font-size: 11.5px;
    padding: 2px 8px;
    border-radius: 5px;
    cursor: pointer;

    &.active {
      background: #ffffff;
      color: #1d6fe2;
      font-weight: 600;
      box-shadow: 0 1px 2px rgba(24, 52, 92, 0.08);
    }
  }
}

.wb-link-btn {
  border: 0;
  background: transparent;
  color: #2c74df;
  font-size: 12px;
  cursor: pointer;
  padding: 0;
  white-space: nowrap;

  &:hover { text-decoration: underline; }
}

/* 紧凑文件产物行 */
.wb-file-rows {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.wb-file-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 10px;
  border: 1px solid #e6edf7;
  border-radius: 8px;
  background: #fafcff;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #4b8bff;
    background: #f3f8ff;
  }
}

.wb-file-row-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.wb-file-name {
  font-size: 13px;
  font-weight: 500;
  color: #24354a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-file-size {
  font-size: 11.5px;
  color: #8b9bb2;
  white-space: nowrap;
  flex-shrink: 0;
}

.wb-file-row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.wb-row-btn {
  border: 1px solid #d7e3f3;
  background: #ffffff;
  color: #385170;
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #3b7eff;
    color: #1d6fe2;
  }
  &.is-primary {
    background: #eef4ff;
    border-color: #b7d2fc;
    color: #1a64d8;
    font-weight: 500;
    &:hover {
      background: #e1ecff;
      border-color: #3b7eff;
    }
  }
}

.wb-file-badge {
  font-size: 10px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 4px;
  flex-shrink: 0;

  &.is-pdf { background: #fff0ee; color: #cf2e2e; }
  &.is-sup { background: #e8f1ff; color: #245fd6; }
  &.is-md { background: #ebf8f2; color: #18864b; }
  &.is-img { background: #f3ecff; color: #6c3fd1; }
  &.is-data { background: #fff7e6; color: #c76b00; }
  &.is-txt { background: #f1f4f9; color: #5c6e85; }
}

/* 执行阶段 */
.wb-stages-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.wb-stage-card {
  border: 1px solid #eef2f7;
  border-left: 3px solid #cbd7e8;
  border-radius: 8px;
  padding: 10px 12px;
  background: #ffffff;

  &.stage-succeeded { border-left-color: #22a85f; }
  &.stage-running { border-left-color: #2b7bf3; background: #fbfdff; }
  &.stage-waiting_human { border-left-color: #ef6c00; }
  &.stage-failed { border-left-color: #df3232; }
}

.wb-stage-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 6px;
}

.wb-stage-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;

  strong {
    font-size: 13.5px;
    font-weight: 600;
    color: #1f2f42;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
}

.wb-stage-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  font-size: 11.5px;
  color: #8a9bb3;
  white-space: nowrap;
}

.wb-stage-state {
  font-weight: 600;
  &.is-succeeded { color: #1b8c4e; }
  &.is-running { color: #1d6fe2; }
  &.is-waiting_human { color: #cf5614; }
  &.is-failed { color: #cf2a2a; }
}

.wb-stage-summary {
  font-size: 12.5px;
  color: #465870;
  line-height: 1.65;
  padding-left: 15px;
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;

  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 12.5px;
    line-height: 1.65;
    overflow-wrap: anywhere;
    word-break: break-word;
    p { margin: 2px 0; }
    ul, ol { margin: 4px 0; padding-left: 18px; }
    pre {
      max-width: 100%;
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
      overflow-x: auto;
      box-sizing: border-box;
    }
    code {
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
    }
  }
}

.wb-muted-text {
  margin: 0;
  color: #8797ad;
}

/* 关键思考过程（CoT 文本 + 工具节点） */
.wb-cot-stream {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 320px;
  overflow-y: auto;
  overflow-x: hidden;
  padding-right: 4px;
  min-width: 0;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-cot-text {
  padding: 8px 10px;
  border-radius: 8px;
  background: #f8fafd;
  border-left: 2px solid #cbd9ec;
  font-size: 12.5px;
  color: #44566c;
  line-height: 1.65;
  min-width: 0;
  max-width: 100%;
  box-sizing: border-box;
  overflow-wrap: anywhere;
  word-break: break-word;

  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 12.5px;
    line-height: 1.65;
    overflow-wrap: anywhere;
    word-break: break-word;
    p, li, blockquote {
      overflow-wrap: anywhere;
      word-break: break-word;
    }
    p { margin: 2px 0; }
    ul, ol { margin: 3px 0; padding-left: 18px; }
    pre {
      margin: 4px 0;
      padding: 6px 8px;
      max-width: 100%;
      box-sizing: border-box;
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
      overflow-x: hidden;
      background: #f1f5fb;
      border-radius: 6px;
    }
    code {
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
    }
  }
}

.wb-cot-tool {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  align-self: flex-start;
  padding: 3px 10px;
  border-radius: 999px;
  background: #f3f6fb;
  border: 1px solid #e4ecf6;
  font-size: 11.5px;
  color: #4c617c;

  &.is-running {
    background: #ebf4ff;
    border-color: #c3dcff;
    color: #1d6fe2;
  }
  &.is-error {
    background: #fff2f2;
    border-color: #f6caca;
    color: #c73232;
  }
}

.wb-cot-tool-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #23a860;
}

.wb-cot-tool-name {
  font-weight: 500;
}

.wb-cot-tool-state {
  color: #8092aa;
}

.wb-cot-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
  font-size: 11px;
  color: #8b9bb2;
}

.wb-cot-tag {
  font-size: 10.5px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 4px;
  background: #edf3fb;
  color: #4a6890;

  &.is-think {
    background: #f2edff;
    color: #6a44cc;
  }
}

.wb-cot-live-hint {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #2468d6;
  padding: 4px 2px 0;
}

.wb-empty-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 16px 12px;
  font-size: 12.5px;
  color: #8293aa;
  background: #fafcff;
  border-radius: 8px;
  text-align: center;

  &.is-warn {
    background: #fffaf0;
    color: #ad5700;
  }
}

/* 大屏产物预览弹窗 */
.wb-dialog-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-right: 28px;
}

.wb-dialog-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.wb-dialog-filename {
  font-size: 15px;
  font-weight: 600;
  color: #1c2b3e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-dialog-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.wb-dialog-body {
  min-height: 480px;
}

.wb-dialog-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 480px;
  font-size: 13.5px;
  color: #7c8da6;
}

.wb-dialog-pdf-frame {
  display: block;
  width: 100%;
  height: 76vh;
  border: 1px solid #e6edf7;
  border-radius: 8px;
  background: #f5f7fa;
}

.wb-dialog-md {
  max-height: 76vh;
  overflow-y: auto;
  padding: 12px 18px;
  background: #ffffff;
  border: 1px solid #edf2f8;
  border-radius: 8px;

  :deep(.markdown-content) {
    background: #ffffff !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 14px;
    line-height: 1.85;
    table {
      width: 100%;
      border-collapse: collapse;
      margin: 10px 0;
    }
    th {
      background: #f7f9fc;
      font-weight: 600;
    }
    th, td {
      border: 1px solid #e4ecf5;
      padding: 7px 10px;
    }
    pre {
      max-width: 100%;
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
      overflow-x: auto;
      box-sizing: border-box;
    }
    code {
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
    }
  }
}

.wb-dialog-img {
  text-align: center;
  max-height: 76vh;
  overflow: auto;
  img {
    max-width: 100%;
    max-height: 74vh;
    border-radius: 8px;
  }
}

.wb-dialog-text {
  margin: 0;
  padding: 14px 16px;
  max-height: 76vh;
  overflow: auto;
  background: #fafcff;
  border: 1px solid #e6edf7;
  border-radius: 8px;
  color: #263649;
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}
</style>
