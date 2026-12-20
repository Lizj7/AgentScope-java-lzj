<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import MarkdownContent from '@/components/common/MarkdownContent.vue'
import { ArrowDown, ArrowUp, FullScreen, Loading, ScaleToOriginal } from '@element-plus/icons-vue'
import TaskMailDialog from './TaskMailDialog.vue'
import TaskBoardView from './TaskBoardView.vue'
import { useTaskStagesAndCot } from '@/composables/sessions/useTaskStagesAndCot'
import { useWorkspaceFilePreview } from '@/composables/sessions/useWorkspaceFilePreview'
import { useTaskElapsedTimer } from '@/composables/sessions/useTaskElapsedTimer'
import { isActiveTaskStatus } from '@/composables/sessions/asyncJobUtils'
import {
  clampBoardHeightRatio,
  maxBoardHeightRatioForHeight,
  shouldResetBoardOnCotExpand
} from '@/composables/agentTask/conversation/useConversationTaskBoard'

const props = defineProps({
  task: { type: Object, required: true },
  allTasks: { type: Array, default: () => [] },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  activeAsyncJob: { type: Object, default: null },
  toolNameMap: { type: Object, default: () => ({}) },
  stageNameMap: { type: Object, default: () => ({}) },
  id: { type: String },
  collapsed: { type: Boolean, default: false },
  boardFilter: { type: String, default: 'all' },
  boardExpanded: { type: Boolean, default: false },
  boardHeightRatio: { type: Number, default: null },
  expandedWide: { type: Boolean, default: false },
  retryingTaskId: { type: String, default: '' }
})
const emit = defineEmits([
  'toggle-collapse',
  'select-task',
  'cancel-task',
  'retry-task',
  'focus-review',
  'update:board-filter',
  'toggle-board-expand',
  'update:board-height-ratio',
  'reset-board-height',
  'toggle-wide'
])

// 1. 执行阶段、CoT 思考块与实时工具提示
const {
  labels,
  statusText,
  asyncJobProgress,
  asyncServiceEvents,
  stagesExpanded,
  cotExpanded,
  stagesScrollRef,
  cotScrollRef,
  onStagesScroll,
  onCotScroll,
  currentQueuePos,
  canCancelActive,
  stages,
  cotTextBlocks,
  activeRunningTool,
  cotPreviewText,
  toggleCot
} = useTaskStagesAndCot(props)

// 2. 工作区产物作用域筛选、大屏 Blob 预览弹窗与下载
const {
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
  previewUrl,
  formatFileSize,
  fileBadge,
  openFilePreviewModal,
  handlePreviewDialogClosed,
  handleDownloadFile,
  openInNewTab
} = useWorkspaceFilePreview(props)

// 3. 发送 PDF 报告邮件弹窗（支持看板卡片与底部产物区共用）
const mailDialogRef = ref(null)
const mailContext = ref(null)

const activeMailTask = computed(() => mailContext.value?.task || props.task)
const activeMailFiles = computed(() => mailContext.value?.files || visibleFiles.value)

function handleBoardSendMail({ task, files }) {
  mailContext.value = { task, files }
  mailDialogRef.value?.openMailDialog()
}

function openFileMailDialog(file) {
  const ownerTask = props.allTasks.find((item) => item.id === file?.sessionId) || props.task
  mailContext.value = { task: ownerTask, files: [file] }
  mailDialogRef.value?.openMailDialog()
}

function isCurrentTaskArtifact(file) {
  return Boolean(file?.sessionId && file.sessionId === props.task?.id)
}

// 4. 上区看板与中区详情之间的垂直拖拽分隔条
const zonesRef = ref(null)
const isResizingBoard = ref(false)
let moveHandler = null
let upHandler = null

const isSingleCompactBoard = computed(
  () =>
    props.allTasks.length <= 1 &&
    !props.boardExpanded &&
    props.boardHeightRatio === null
)

const boardZoneStyle = computed(() => {
  if (props.boardHeightRatio !== null) {
    return { flex: `0 0 ${props.boardHeightRatio}%` }
  }
  return {}
})

function stopBoardResize() {
  if (!isResizingBoard.value) {
    return
  }
  isResizingBoard.value = false
  if (moveHandler) {
    window.removeEventListener('mousemove', moveHandler)
    moveHandler = null
  }
  if (upHandler) {
    window.removeEventListener('mouseup', upHandler)
    window.removeEventListener('blur', upHandler)
    upHandler = null
  }
  document.body.style.cursor = ''
  document.body.style.userSelect = ''
}

function handleToggleCot() {
  const willExpand = !cotExpanded.value
  toggleCot()
  if (
    willExpand &&
    shouldResetBoardOnCotExpand({
      boardExpanded: props.boardExpanded,
      boardHeightRatio: props.boardHeightRatio
    })
  ) {
    emit('reset-board-height')
  }
}

function startBoardResize(event) {
  stopBoardResize()
  if (event.button !== 0 || props.allTasks.length < 2) {
    return
  }
  const zonesEl = zonesRef.value
  if (!zonesEl) {
    return
  }
  event.preventDefault()
  isResizingBoard.value = true
  document.body.style.cursor = 'row-resize'
  document.body.style.userSelect = 'none'

  moveHandler = (moveEvent) => {
    const rect = zonesEl.getBoundingClientRect()
    if (rect.height <= 0) {
      return
    }
    const rawPercent = ((moveEvent.clientY - rect.top) / rect.height) * 100
    const dynamicMax = maxBoardHeightRatioForHeight(rect.height)
    emit('update:board-height-ratio', Math.min(dynamicMax, clampBoardHeightRatio(rawPercent)))
  }

  upHandler = () => {
    stopBoardResize()
  }

  window.addEventListener('mousemove', moveHandler)
  window.addEventListener('mouseup', upHandler)
  window.addEventListener('blur', upHandler)
}

function handleBoardFocusDetail(task) {
  emit('select-task', task)
  if (props.boardExpanded || props.boardHeightRatio !== null) {
    emit('reset-board-height')
  }
}

onBeforeUnmount(() => {
  stopBoardResize()
})

// 5. 当前选中子任务耗时实时计时器
const { elapsedDisplay } = useTaskElapsedTimer({
  taskGetter: () => props.task
})
</script>

<template>
  <div class="workbench-outer" :class="{ 'is-collapsed': collapsed }">
    <aside class="workbench-shell" aria-label="任务工作台">
      <!-- 顶栏：极简统一头部（无双 Tab 切换） -->
      <header class="workbench-header">
        <div class="workbench-title-left">
          <h2 class="workbench-title">任务工作台</h2>
          <span class="wb-header-count" :title="`共 ${allTasks.length} 个子任务`">
            {{ allTasks.length }}
          </span>
        </div>
        <div class="workbench-title-actions">
          <button
            type="button"
            class="wb-action-btn wb-wide-btn"
            :class="{ 'is-active': expandedWide }"
            :title="expandedWide ? '还原分屏视图' : '宽屏展开工作台'"
            @click="emit('toggle-wide')"
          >
            <el-icon :size="12">
              <ScaleToOriginal v-if="expandedWide" />
              <FullScreen v-else />
            </el-icon>
            <span>{{ expandedWide ? '分屏' : '宽屏' }}</span>
          </button>
          <button
            type="button"
            class="wb-action-btn"
            title="收起工作台"
            @click="emit('toggle-collapse')"
          >
            收起
          </button>
        </div>
      </header>

      <!-- 主体三段式内容区：上区看板 + 可拖拽分隔条 + 中区当前任务详情 -->
      <div ref="zonesRef" class="wb-zones" :class="{ 'is-resizing-board': isResizingBoard }">
        <!-- 上区：任务看板（默认约 1/3 高度，支持一键放大或拖拽调高） -->
        <div
          class="wb-zone-board"
          :class="{
            'is-expanded': boardExpanded && boardHeightRatio === null,
            'has-custom-height': boardHeightRatio !== null,
            'is-single-task': isSingleCompactBoard
          }"
          :style="boardZoneStyle"
        >
          <TaskBoardView
            :tasks="allTasks"
            :active-task-id="task.id"
            :filter="boardFilter"
            :expanded="boardExpanded"
            :task-meta-map="taskMetaMap"
            :workspace-files="workspaceFiles"
            :retrying-task-id="retryingTaskId"
            :tool-name-map="toolNameMap"
            :stage-name-map="stageNameMap"
            @update:filter="emit('update:board-filter', $event)"
            @select-task="emit('select-task', $event)"
            @focus-detail="handleBoardFocusDetail"
            @cancel-task="emit('cancel-task', $event)"
            @retry-task="emit('retry-task', $event)"
            @focus-review="emit('focus-review', $event)"
            @send-mail="handleBoardSendMail"
            @toggle-expand="emit('toggle-board-expand')"
          />
        </div>

        <!-- 精致水平拖拽分隔条（双击恢复默认 1/3 高度） -->
        <div
          v-if="allTasks.length >= 2"
          class="wb-board-resizer"
          :class="{ 'is-active': isResizingBoard }"
          role="separator"
          aria-orientation="horizontal"
          aria-label="拖动调整任务看板与详情区域高度"
          title="拖动调整高度，双击恢复默认 1/3 比例"
          @mousedown="startBoardResize"
          @dblclick="emit('reset-board-height')"
        >
          <span class="wb-board-resizer-handle" />
        </div>

        <!-- 中区：当前选中任务详情（自适应剩余主空间） -->
        <div class="wb-zone-detail">
          <!-- 紧凑单行当前任务头 -->
          <div class="wb-current-task-bar">
            <div class="wb-current-task-left">
              <span class="wb-status-pill" :class="`is-${task.status}`">
                <el-icon
                  v-if="['running', 'waiting_async_job'].includes(task.status)"
                  class="is-loading"
                  :size="11"
                >
                  <Loading />
                </el-icon>
                <span>{{ statusText }}</span>
              </span>
              <strong class="wb-current-task-title" :title="task.title || task.id">
                {{ task.title || '子智能体分析任务' }}
              </strong>
              <span v-if="elapsedDisplay" class="wb-elapsed">耗时 {{ elapsedDisplay }}</span>
            </div>

            <div class="wb-current-task-actions">
              <button
                v-if="task.status === 'waiting_human'"
                type="button"
                class="wb-action-btn is-warn is-compact"
                @click="emit('focus-review', task)"
              >
                去确认
              </button>
              <button
                v-if="task.status === 'failed'"
                type="button"
                class="wb-action-btn is-primary is-compact"
                :disabled="retryingTaskId === task.id"
                @click="emit('retry-task', task)"
              >
                {{ retryingTaskId === task.id ? '重试中…' : '重试' }}
              </button>
              <button
                v-if="canCancelActive"
                type="button"
                class="wb-action-btn is-danger is-compact"
                @click="emit('cancel-task', task)"
              >
                {{ task.status === 'queued' ? '取消排队' : '停止' }}
              </button>
            </div>
          </div>

          <div class="wb-detail-body">
            <!-- 执行阶段列表（独立滚动） -->
            <section
              class="wb-section wb-section-stages"
              :class="{ 'is-collapsed-section': !stagesExpanded }"
            >
              <div class="wb-section-head">
                <h3>
                  执行阶段
                  <span class="wb-count-pill">{{ stages.length }}</span>
                </h3>
                <button type="button" class="wb-link-btn" @click="stagesExpanded = !stagesExpanded">
                  {{ stagesExpanded ? '收起' : '展开' }}
                </button>
              </div>

              <div
                v-show="stagesExpanded"
                ref="stagesScrollRef"
                class="wb-stages-list"
                @scroll="onStagesScroll"
              >
                <div v-if="task.status === 'queued'" class="wb-empty-state is-warn">
                  任务排队等待执行{{ currentQueuePos > 0 ? `（当前第 ${currentQueuePos} 位）` : '' }}，空出并发槽位后将自动启动。
                </div>
                <div v-else-if="task.status === 'cancelled'" class="wb-empty-state">
                  该子任务已取消。
                </div>
                <div v-else-if="task.status === 'waiting_async_job'" class="wb-async-progress">
                  <div class="wb-async-progress-head">
                    <span class="wb-async-title">
                      <el-icon class="is-loading" :size="13"><Loading /></el-icon>
                      <span>{{ asyncJobProgress?.stageText || `${statusText}，正在等待后台服务返回…` }}</span>
                    </span>
                    <span v-if="asyncJobProgress?.hasCount" class="wb-async-count">
                      {{ asyncJobProgress.countText }}
                    </span>
                  </div>
                  <div
                    class="wb-async-bar"
                    :class="{ 'is-indeterminate': !asyncJobProgress?.hasCount }"
                    :role="asyncJobProgress?.hasCount ? 'progressbar' : undefined"
                    :aria-valuenow="asyncJobProgress?.hasCount ? asyncJobProgress.percent : undefined"
                    aria-valuemin="0"
                    aria-valuemax="100"
                  >
                    <span
                      v-if="asyncJobProgress?.hasCount"
                      class="wb-async-bar-fill"
                      :style="{ width: `${asyncJobProgress.percent}%` }"
                    />
                  </div>
                </div>
                <div v-else-if="!stages.length && task.status === 'running'" class="wb-empty-state">
                  <el-icon class="is-loading" :size="14"><Loading /></el-icon>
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
                        <el-icon
                          v-if="['running', 'waiting_async_job'].includes(stage.status)"
                          class="is-loading"
                          :size="11"
                        >
                          <Loading />
                        </el-icon>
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
                          : stage.status === 'waiting_async_job'
                            ? asyncJobProgress?.stageText || '正在等待后台服务完成…'
                            : stage.status === 'running'
                              ? '正在执行本阶段分析...'
                              : labels[stage.status] || stage.status
                      }}
                    </p>
                  </div>
                </article>

                <div
                  v-if="asyncServiceEvents.length"
                  class="wb-async-events"
                  aria-label="后台服务事件日志"
                >
                  <div
                    v-for="item in asyncServiceEvents"
                    :key="item.id"
                    class="wb-async-event-item"
                    :class="{ 'is-error': item.isError, 'is-completed': item.isCompleted }"
                  >
                    <div class="wb-async-event-top">
                      <strong>{{ item.title }}</strong>
                      <time v-if="item.time">{{ item.time }}</time>
                    </div>
                    <p v-if="item.detail">{{ item.detail }}</p>
                  </div>
                </div>
              </div>
            </section>

            <!-- 模型思考过程（默认折叠，切换任务自动收起，运行中不自动展开） -->
            <section
              v-if="cotTextBlocks.length || task.status === 'running'"
              class="wb-section wb-section-cot"
              :class="{ 'is-collapsed-section': !cotExpanded }"
            >
              <button
                type="button"
                class="wb-cot-toggle-bar"
                :aria-expanded="cotExpanded"
                :title="cotPreviewText"
                @click="handleToggleCot"
              >
                <div class="wb-section-head-left">
                  <span class="wb-cot-heading">
                    <el-icon v-if="task.status === 'running'" class="is-loading wb-cot-spinner" :size="12">
                      <Loading />
                    </el-icon>
                    <span v-else class="wb-cot-spark" aria-hidden="true">✦</span>
                    <strong>模型思考过程</strong>
                    <span class="wb-count-pill">共 {{ cotTextBlocks.length }} 条</span>
                  </span>
                  <span
                    v-if="!cotExpanded"
                    class="wb-cot-preview"
                    :class="{ 'is-live': task.status === 'running' }"
                  >
                    {{ cotPreviewText }}
                  </span>
                </div>
                <span class="wb-cot-toggle-label">
                  <span>{{ cotExpanded ? '收起' : '展开' }}</span>
                  <el-icon :size="12">
                    <ArrowUp v-if="cotExpanded" />
                    <ArrowDown v-else />
                  </el-icon>
                </span>
              </button>

              <div
                v-show="cotExpanded"
                ref="cotScrollRef"
                class="wb-cot-stream"
                @scroll="onCotScroll"
              >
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
              </div>
            </section>
          </div>
        </div>
      </div>

      <!-- 下区：工作区产物区（永远固定在右侧工作台最底部） -->
      <section
        class="wb-artifacts-dock"
        :class="{ 'is-collapsed-section': !workspaceExpanded }"
        aria-label="工作区产物"
      >
        <div class="wb-dock-head">
          <div class="wb-dock-title-group">
            <h3>
              工作区产物
              <span class="wb-count-pill">{{ visibleFiles.length }}</span>
            </h3>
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
                汇总 ({{ supervisorFiles.length }})
              </button>
              <button type="button" :class="{ active: fileScope === 'all' }" @click="fileScope = 'all'">
                全部 ({{ workspaceFiles.length }})
              </button>
            </div>
          </div>
          <button
            type="button"
            class="wb-link-btn"
            @click="workspaceExpanded = !workspaceExpanded"
          >
            {{ workspaceExpanded ? '收起' : '展开' }}
          </button>
        </div>

        <div v-show="workspaceExpanded" class="wb-dock-body">
          <div v-if="!visibleFiles.length" class="wb-empty-state is-compact">
            {{
              isActiveTaskStatus(task.status)
                ? '产物（PDF / Excel / Markdown）生成后将固定在此，点击可预览或下载。'
                : '当前范围暂无产物文件。'
            }}
          </div>
          <div v-else class="wb-file-rows" aria-label="工作区产物列表">
            <div
              v-for="file in visibleFiles"
              :key="file.target"
              class="wb-file-row"
              :class="{ 'is-current-task-file': fileScope === 'all' && allTasks.length > 1 && isCurrentTaskArtifact(file) }"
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
                <button type="button" class="wb-row-btn" @click="openFileMailDialog(file)">
                  发邮件
                </button>
              </div>
            </div>
          </div>
        </div>
      </section>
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
            v-if="previewUrl"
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
        v-else-if="previewUrl"
        class="wb-dialog-pdf-frame"
        :src="previewUrl"
        :title="previewFile?.fileName"
        referrerpolicy="no-referrer"
      />
      <div v-else class="wb-dialog-loading">
        该文件格式暂不支持在线预览，请点击右上角“下载文件”查看。
      </div>
    </div>
  </el-dialog>

  <!-- 发送邮件弹窗（独立组件，看板卡片与底部产物区共用） -->
  <TaskMailDialog
    :id="id"
    ref="mailDialogRef"
    :task="activeMailTask"
    :visible-files="activeMailFiles"
  />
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

/* 顶栏：极简统一头部 */
.workbench-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 12px;
  border-bottom: 1px solid #edf2f8;
  background: #ffffff;
}

.workbench-title-left {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.workbench-title {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: #1c2b3e;
  white-space: nowrap;
}

.wb-header-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  background: #e8f1ff;
  color: #1d6fe2;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.workbench-title-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

/* 主体弹性容器：上区看板 + 分隔条 + 中区详情 */
.wb-zones {
  flex: 1 1 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;

  &.is-resizing-board {
    .wb-zone-board,
    .wb-zone-detail {
      transition: none;
    }
  }
}

@media (max-height: 620px) {
  .wb-zones {
    overflow-y: auto;
  }
}

/* 上区：任务看板（默认约 1/3 高度，支持放大与拖拽，严格预留中区最小高度） */
.wb-zone-board {
  flex: 0 0 33%;
  min-height: min(170px, calc(100% - 156px));
  max-height: min(40%, calc(100% - 156px));
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-bottom: 1px solid #edf2f8;
  transition: flex-basis 0.18s ease, max-height 0.18s ease;

  &.is-single-task {
    flex: 0 0 auto;
    min-height: 0;
    max-height: min(36%, calc(100% - 156px));
  }

  &.is-expanded {
    flex: 0 0 70%;
    min-height: min(220px, calc(100% - 156px));
    max-height: calc(100% - 156px);
  }

  &.has-custom-height {
    min-height: min(120px, calc(100% - 156px));
    max-height: calc(100% - 156px);
  }
}

/* 水平拖拽分隔条 */
.wb-board-resizer {
  flex: 0 0 8px;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f4f7fc;
  border-bottom: 1px solid #e6edf7;
  cursor: row-resize;
  user-select: none;
  transition: background-color 0.15s ease;

  &:hover,
  &.is-active {
    background: #e6effd;

    .wb-board-resizer-handle {
      background: #3b7eff;
      width: 44px;
    }
  }
}

.wb-board-resizer-handle {
  width: 30px;
  height: 3px;
  border-radius: 999px;
  background: #cbd6e6;
  transition: background-color 0.15s ease, width 0.15s ease;
}

/* 中区：当前选中任务详情 */
.wb-zone-detail {
  flex: 1 1 0;
  min-height: 150px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #ffffff;
}

.wb-current-task-bar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 7px 12px;
  border-bottom: 1px solid #edf2f8;
  background: #fcfdff;
}

.wb-current-task-left {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  flex: 1;
}

.wb-current-task-title {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  font-weight: 600;
  color: #1c2b3e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-current-task-actions {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.wb-detail-body {
  flex: 1 1 0;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 8px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-elapsed {
  font-size: 11px;
  color: #7c8da6;
  white-space: nowrap;
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.wb-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 600;
  padding: 1px 7px;
  border-radius: 999px;
  line-height: 1.5;
  white-space: nowrap;

  &.is-running,
  &.is-waiting_async_job { background: #e8f3ff; color: #1d6fe2; }
  &.is-queued { background: #fff7e6; color: #d46b08; }
  &.is-waiting_human { background: #fff1e6; color: #cf5614; }
  &.is-succeeded,
  &.is-completed,
  &.is-success { background: #eaf8f0; color: #1a8a4b; }
  &.is-failed { background: #fff0f0; color: #cf2a2a; }
  &.is-cancelled,
  &.is-stopped { background: #f2f4f7; color: #6b778c; }
}

.wb-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 6px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #3a5270;
  cursor: pointer;
  white-space: nowrap;

  &.is-compact {
    font-size: 11.5px;
    padding: 2px 8px;
  }

  &:hover:not(:disabled) {
    border-color: #3b7eff;
    color: #1961d4;
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }

  &.is-active {
    background: #eef5ff;
    border-color: #3b7eff;
    color: #1961d4;
    font-weight: 500;
  }

  &.is-primary {
    border-color: #2b6be6;
    background: #2b6be6;
    color: #ffffff;
    &:hover:not(:disabled) { background: #1d5cd4; border-color: #1d5cd4; color: #ffffff; }
  }

  &.is-warn {
    border-color: #ef6c00;
    background: #ef6c00;
    color: #ffffff;
    &:hover { background: #d85f00; border-color: #d85f00; color: #ffffff; }
  }

  &.is-danger {
    border-color: #f4d0d0;
    color: #c73c3c;
    &:hover { background: #fff4f4; border-color: #e06c6c; color: #c73c3c; }
  }
}

.wb-stage-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running,
  &.dot-waiting_async_job {
    background: #2678f3;
    box-shadow: 0 0 0 3px rgba(38, 120, 243, 0.2);
    animation: wbStagePulse 1.5s ease-in-out infinite;
  }
  &.dot-queued { background: #e68a00; }
  &.dot-waiting_human { background: #ef6c00; }
  &.dot-succeeded,
  &.dot-completed,
  &.dot-success { background: #1ea85a; }
  &.dot-failed { background: #df3232; }
}

@keyframes wbStagePulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.4; }
}

.wb-section {
  border: 1px solid #edf2f8;
  border-radius: 9px;
  background: #ffffff;
  padding: 9px 11px;

  &.is-collapsed-section {
    flex: 0 0 auto;
    min-height: 0;

    .wb-section-head {
      margin-bottom: 0;
    }
  }
}

.wb-section-stages {
  flex: 1 1 0;
  min-height: 76px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.wb-section-cot {
  flex: 0 1 42%;
  min-height: 72px;
  max-height: min(45%, 196px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding: 0;
  background: #f8fafd;
  border-color: #e6edf7;
  transition: border-color 0.15s ease;

  &:hover {
    border-color: #bfd6ff;
  }

  &.is-collapsed-section {
    flex: 0 0 auto;
    min-height: auto;
    max-height: none;
  }
}

.wb-cot-toggle-bar {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 7px 11px;
  border: 0;
  background: transparent;
  cursor: pointer;
  text-align: left;
  flex-shrink: 0;
}

.wb-cot-heading {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
  font-size: 12.5px;
  color: #24354a;
  white-space: nowrap;
}

.wb-cot-spinner {
  color: #1d6fe2;
}

.wb-cot-spark {
  font-size: 11px;
  color: #6a44cc;
  line-height: 1;
}

.wb-cot-preview {
  min-width: 0;
  flex: 1;
  font-size: 11.5px;
  color: #6b7d94;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;

  &.is-live {
    color: #1e60cc;
  }
}

.wb-cot-toggle-label {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 11.5px;
  font-weight: 500;
  color: #2c74df;
  white-space: nowrap;
}

.wb-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 7px;
  flex-shrink: 0;

  h3 {
    margin: 0;
    font-size: 13px;
    font-weight: 600;
    color: #1e2e42;
    display: flex;
    align-items: center;
    gap: 5px;
    white-space: nowrap;
    flex-shrink: 0;
  }
}

.wb-section-head-left {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  flex: 1;
}

.wb-count-pill {
  font-size: 10.5px;
  font-weight: 500;
  padding: 0 6px;
  border-radius: 999px;
  background: #f0f4fa;
  color: #516680;
  line-height: 1.5;
  font-variant-numeric: tabular-nums;
}

/* 下区：固定在最底部的工作区产物坞 */
.wb-artifacts-dock {
  flex: 0 0 auto;
  border-top: 1px solid #dce6f5;
  background: #fbfdff;
  padding: 8px 12px 9px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  box-shadow: 0 -2px 10px rgba(24, 52, 92, 0.04);

  &.is-collapsed-section {
    padding: 7px 12px;
    gap: 0;
  }
}

.wb-dock-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-shrink: 0;
}

.wb-dock-title-group {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;

  h3 {
    margin: 0;
    font-size: 13px;
    font-weight: 600;
    color: #1e2e42;
    display: inline-flex;
    align-items: center;
    gap: 5px;
    white-space: nowrap;
    flex-shrink: 0;
  }
}

.wb-dock-body {
  min-height: 0;
}

.wb-scope-switch {
  display: inline-flex;
  background: #eef3fa;
  padding: 2px;
  border-radius: 6px;
  gap: 2px;

  button {
    border: 0;
    background: transparent;
    color: #5b708b;
    font-size: 11px;
    padding: 1px 7px;
    border-radius: 4px;
    cursor: pointer;
    white-space: nowrap;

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
  font-size: 11.5px;
  cursor: pointer;
  padding: 0;
  white-space: nowrap;
  flex-shrink: 0;

  &:hover { text-decoration: underline; }
}

/* 紧凑文件产物行（固定高度上限独立滚动） */
.wb-file-rows {
  display: flex;
  flex-direction: column;
  gap: 5px;
  max-height: 156px;
  overflow-y: auto;
  padding-right: 2px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-file-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 9px;
  border: 1px solid #e6edf7;
  border-radius: 7px;
  background: #ffffff;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #4b8bff;
    background: #f3f8ff;
  }

  &.is-current-task-file {
    border-color: #a8c7ff;
    border-left: 3px solid #3b7eff;
    background: #f2f7ff;
  }
}

.wb-file-row-left {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  flex: 1;
}

.wb-file-name {
  font-size: 12.5px;
  font-weight: 500;
  color: #24354a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-file-size {
  font-size: 11px;
  color: #8b9bb2;
  white-space: nowrap;
  flex-shrink: 0;
}

.wb-file-row-actions {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.wb-row-btn {
  border: 1px solid #d7e3f3;
  background: #ffffff;
  color: #385170;
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 5px;
  cursor: pointer;
  white-space: nowrap;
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
  padding: 1px 5px;
  border-radius: 4px;
  flex-shrink: 0;

  &.is-pdf { background: #fff0ee; color: #cf2e2e; }
  &.is-excel { background: #e8f7ee; color: #1a8a4b; }
  &.is-sup { background: #e8f1ff; color: #245fd6; }
  &.is-md { background: #e8f3ff; color: #1d6fe2; }
  &.is-img { background: #f3ecff; color: #6c3fd1; }
  &.is-data { background: #fff7e6; color: #c76b00; }
  &.is-txt { background: #f1f4f9; color: #5c6e85; }
}

/* 执行阶段 */
.wb-stages-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 3px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-stage-card {
  border: 1px solid #eef2f7;
  border-left: 3px solid #cbd7e8;
  border-radius: 7px;
  padding: 8px 10px;
  background: #ffffff;
  flex-shrink: 0;

  &.stage-succeeded,
  &.stage-completed,
  &.stage-success {
    border-left-color: #22a85f;
    background: #ffffff;
  }
  &.stage-running,
  &.stage-waiting_async_job {
    border-color: #cfe2ff;
    border-left-color: #2b7bf3;
    background: #f5f9ff;
  }
  &.stage-waiting_human { border-left-color: #ef6c00; }
  &.stage-failed { border-left-color: #df3232; }
}

.wb-stage-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 4px;
}

.wb-stage-title {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  flex: 1;

  strong {
    font-size: 13px;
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
  gap: 7px;
  flex-shrink: 0;
  font-size: 11px;
  color: #8a9bb3;
  white-space: nowrap;
}

.wb-stage-state {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-weight: 600;
  &.is-succeeded,
  &.is-completed,
  &.is-success { color: #1b8c4e; }
  &.is-running,
  &.is-waiting_async_job { color: #1d6fe2; }
  &.is-waiting_human { color: #cf5614; }
  &.is-failed { color: #cf2a2a; }
}

.wb-async-progress {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 9px 11px;
  border-radius: 8px;
  border: 1px solid #cfe2ff;
  background: #f5f9ff;
  flex-shrink: 0;
}

.wb-async-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #264d80;
}

.wb-async-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.wb-async-count {
  flex-shrink: 0;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

.wb-async-bar {
  position: relative;
  height: 5px;
  border-radius: 999px;
  background: #e1ecfc;
  overflow: hidden;

  &.is-indeterminate::after {
    content: '';
    position: absolute;
    top: 0;
    left: -38%;
    width: 38%;
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(90deg, rgba(43, 123, 243, 0.15), #2b7bf3, #52a4ff, rgba(43, 123, 243, 0.15));
    animation: wbAsyncSlide 1.8s ease-in-out infinite;
  }
}

.wb-async-bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

@keyframes wbAsyncSlide {
  0% { left: -38%; }
  100% { left: 100%; }
}

.wb-async-events {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 7px 9px;
  border-radius: 7px;
  border: 1px dashed #d7e3f3;
  background: #fafcff;
}

.wb-async-event-item {
  font-size: 11.5px;
  color: #495d77;
  line-height: 1.45;

  p {
    margin: 2px 0 0;
    color: #5e728b;
  }

  &.is-error {
    color: #cf2a2a;
    p { color: #cf2a2a; }
  }

  &.is-completed {
    color: #1a8a4b;
  }
}

.wb-async-event-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;

  time {
    font-size: 10.5px;
    color: #8a9bb3;
    flex-shrink: 0;
  }
}

.wb-stage-summary {
  font-size: 12px;
  color: #465870;
  line-height: 1.6;
  padding-left: 14px;
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;

  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 12px;
    line-height: 1.6;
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

/* 关键思考过程（CoT 文本） */
.wb-cot-stream {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 7px;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 6px 11px 9px;
  border-top: 1px solid #edf2f8;
  background: #ffffff;
  min-width: 0;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-cot-text {
  padding: 7px 9px;
  border-radius: 7px;
  background: #f8fafd;
  border-left: 2px solid #cbd9ec;
  font-size: 12px;
  color: #44566c;
  line-height: 1.6;
  min-width: 0;
  max-width: 100%;
  box-sizing: border-box;
  overflow-wrap: anywhere;
  word-break: break-word;

  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 12px;
    line-height: 1.6;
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

.wb-cot-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 3px;
  font-size: 11px;
  color: #8b9bb2;
}

.wb-cot-tag {
  font-size: 10px;
  font-weight: 600;
  padding: 1px 5px;
  border-radius: 4px;
  background: #edf3fb;
  color: #4a6890;

  &.is-think {
    background: #f2edff;
    color: #6a44cc;
  }
}

.wb-empty-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 14px 12px;
  font-size: 12px;
  color: #8293aa;
  background: #fafcff;
  border-radius: 7px;
  text-align: center;

  &.is-compact {
    padding: 9px 10px;
    font-size: 11.5px;
  }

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
</style>
