<script setup>
import { computed, ref } from 'vue'
import MarkdownContent from '@/components/common/MarkdownContent.vue'
import { ArrowDown, ArrowUp, Back, FullScreen, Loading, ScaleToOriginal } from '@element-plus/icons-vue'
import TaskMailDialog from './TaskMailDialog.vue'
import TaskBoardView from './TaskBoardView.vue'
import { useTaskStagesAndCot } from '@/composables/sessions/useTaskStagesAndCot'
import { useWorkspaceFilePreview } from '@/composables/sessions/useWorkspaceFilePreview'
import { useTaskElapsedTimer } from '@/composables/sessions/useTaskElapsedTimer'
import { isActiveTaskStatus } from '@/composables/sessions/asyncJobUtils'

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
  mode: { type: String, default: 'detail' },
  boardFilter: { type: String, default: 'all' },
  expandedWide: { type: Boolean, default: false },
  retryingTaskId: { type: String, default: '' }
})
const emit = defineEmits([
  'toggle-collapse',
  'select-task',
  'cancel-task',
  'retry-task',
  'focus-review',
  'update:mode',
  'update:board-filter',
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

// 3. 发送 PDF 报告邮件弹窗（支持详情区与看板卡片共用）
const mailDialogRef = ref(null)
const mailContext = ref(null)

const activeMailTask = computed(() => mailContext.value?.task || props.task)
const activeMailFiles = computed(() => mailContext.value?.files || visibleFiles.value)

function openDetailMailDialog() {
  mailContext.value = null
  mailDialogRef.value?.openMailDialog()
}

function handleBoardSendMail({ task, files }) {
  mailContext.value = { task, files }
  mailDialogRef.value?.openMailDialog()
}

function handleDetailTaskChange(taskId) {
  const matched = props.allTasks.find((item) => item.id === taskId)
  if (matched) {
    emit('select-task', matched)
  }
}

// 4. 子任务耗时实时计时器
const { elapsedDisplay } = useTaskElapsedTimer({
  taskGetter: () => props.task
})
</script>

<template>
  <div class="workbench-outer" :class="{ 'is-collapsed': collapsed }">
    <aside class="workbench-shell" aria-label="子任务工作台">
      <!-- 1. 固定顶栏：任务看板 ↔ 当前详情双视图切换 + 宽屏展开 -->
      <header class="workbench-header">
        <div class="workbench-title-row">
          <div class="wb-mode-tabs" role="tablist" aria-label="工作台视图">
            <button
              type="button"
              role="tab"
              :aria-selected="mode === 'board'"
              class="wb-mode-tab"
              :class="{ active: mode === 'board' }"
              @click="emit('update:mode', 'board')"
            >
              任务看板
              <span class="wb-mode-count">{{ allTasks.length }}</span>
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="mode === 'detail'"
              class="wb-mode-tab"
              :class="{ active: mode === 'detail' }"
              @click="emit('update:mode', 'detail')"
            >
              当前详情
            </button>
          </div>
          <div class="workbench-title-actions">
            <button
              type="button"
              class="wb-action-btn wb-wide-btn"
              :class="{ 'is-active': expandedWide }"
              :title="expandedWide ? '还原分屏视图' : '宽屏展开看板'"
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
        </div>

        <!-- 详情视图子导航：返回看板 + 任务下拉切换器 + 当前任务快捷操作 -->
        <div v-if="mode === 'detail'" class="wb-detail-subbar">
          <div class="wb-detail-nav">
            <button
              type="button"
              class="wb-back-btn"
              title="返回任务看板"
              @click="emit('update:mode', 'board')"
            >
              <el-icon :size="12"><Back /></el-icon>
              <span>看板</span>
            </button>
            <el-select
              v-if="allTasks.length > 1"
              :model-value="task.id"
              size="small"
              class="wb-task-select"
              placeholder="切换任务"
              @change="handleDetailTaskChange"
            >
              <el-option
                v-for="(item, idx) in allTasks"
                :key="item.id"
                :label="item.title || `任务 ${idx + 1}`"
                :value="item.id"
              >
                <div class="wb-select-opt">
                  <span class="wb-dot" :class="`dot-${item.status}`" />
                  <span class="wb-select-opt-title">{{ item.title || `任务 ${idx + 1}` }}</span>
                </div>
              </el-option>
            </el-select>
            <strong v-else class="wb-detail-title" :title="task.title || task.id">
              {{ task.title || '子智能体分析任务' }}
            </strong>
          </div>

          <div class="wb-detail-status-row">
            <div class="wb-detail-status-left">
              <span class="wb-status-pill" :class="`is-${task.status}`">
                <el-icon
                  v-if="['running', 'waiting_async_job'].includes(task.status)"
                  class="is-loading"
                  :size="12"
                >
                  <Loading />
                </el-icon>
                <span>{{ statusText }}</span>
              </span>
              <span v-if="elapsedDisplay" class="wb-elapsed">耗时 {{ elapsedDisplay }}</span>
            </div>
            <div class="wb-detail-actions">
              <button
                v-if="task.status === 'waiting_human'"
                type="button"
                class="wb-action-btn is-warn"
                @click="emit('focus-review', task)"
              >
                去确认
              </button>
              <button
                v-if="task.status === 'failed'"
                type="button"
                class="wb-action-btn is-primary"
                :disabled="retryingTaskId === task.id"
                @click="emit('retry-task', task)"
              >
                {{ retryingTaskId === task.id ? '重试中…' : '重试' }}
              </button>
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
        </div>
      </header>

      <!-- 视图一：多任务看板 -->
      <TaskBoardView
        v-if="mode === 'board'"
        :tasks="allTasks"
        :active-task-id="task.id"
        :filter="boardFilter"
        :task-meta-map="taskMetaMap"
        :workspace-files="workspaceFiles"
        :retrying-task-id="retryingTaskId"
        :tool-name-map="toolNameMap"
        :stage-name-map="stageNameMap"
        @update:filter="emit('update:board-filter', $event)"
        @select-task="emit('select-task', $event)"
        @cancel-task="emit('cancel-task', $event)"
        @retry-task="emit('retry-task', $event)"
        @focus-review="emit('focus-review', $event)"
        @preview-file="openFilePreviewModal"
        @download-file="handleDownloadFile"
        @send-mail="handleBoardSendMail"
      />

      <!-- 视图二：主体弹性区（执行阶段 + 模型思考过程默认折叠 + 工作区产物） -->
      <div v-else class="workbench-body">
        <!-- 板块一：执行阶段 -->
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

        <!-- 板块二：模型思考过程（默认折叠，整条可点击并显示单行摘要预览） -->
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
            @click="toggleCot"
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

        <!-- 板块三：工作区产物（紧凑文件行，点击后大屏弹窗预览，不再硬塞 iframe） -->
        <section
          class="wb-section wb-section-artifacts"
          :class="{ 'is-collapsed-section': !workspaceExpanded }"
        >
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
                v-if="!isActiveTaskStatus(task.status)"
                type="button"
                class="wb-link-btn"
                @click="openDetailMailDialog"
              >
                发送邮件
              </button>
              <button type="button" class="wb-link-btn" @click="workspaceExpanded = !workspaceExpanded">
                {{ workspaceExpanded ? '收起' : '展开' }}
              </button>
            </div>
          </div>

          <div v-show="workspaceExpanded">
            <div v-if="!visibleFiles.length" class="wb-empty-state">
              {{
                isActiveTaskStatus(task.status)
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

  <!-- 发送邮件弹窗（独立组件，看板卡片与详情区共用） -->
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

.workbench-header {
  flex-shrink: 0;
  padding: 10px 14px;
  border-bottom: 1px solid #edf2f8;
  background: #ffffff;
}

.workbench-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.wb-mode-tabs {
  display: inline-flex;
  align-items: center;
  background: #f2f6fc;
  padding: 3px;
  border-radius: 8px;
  gap: 2px;
}

.wb-mode-tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 0;
  background: transparent;
  color: #526782;
  font-size: 13px;
  font-weight: 500;
  padding: 5px 11px;
  border-radius: 6px;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.15s ease;

  &:hover {
    color: #1961d4;
  }

  &.active {
    background: #ffffff;
    color: #1961d4;
    font-weight: 600;
    box-shadow: 0 1px 3px rgba(24, 52, 92, 0.08);
  }
}

.wb-mode-count {
  font-size: 11px;
  padding: 0 6px;
  border-radius: 999px;
  background: #e6effc;
  color: #1d6fe2;
  line-height: 1.5;
  font-variant-numeric: tabular-nums;
}

.workbench-title-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.wb-detail-subbar {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 10px;
  padding-top: 9px;
  border-top: 1px solid #f0f4fa;
}

.wb-detail-nav {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.wb-back-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  padding: 4px 8px;
  border-radius: 6px;
  border: 1px solid #dce5f2;
  background: #f9fbfe;
  color: #3a5270;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;

  &:hover {
    border-color: #3b7eff;
    color: #1961d4;
    background: #eef5ff;
  }
}

.wb-task-select {
  flex: 1;
  min-width: 0;
}

.wb-select-opt {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.wb-select-opt-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-detail-title {
  flex: 1;
  min-width: 0;
  font-size: 13.5px;
  font-weight: 600;
  color: #1c2b3e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wb-detail-status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.wb-detail-status-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.wb-detail-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.wb-elapsed {
  font-size: 12px;
  color: #7c8da6;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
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

  &.is-running,
  &.is-waiting_async_job { background: #e8f3ff; color: #1d6fe2; }
  &.is-queued { background: #fff7e6; color: #d46b08; }
  &.is-waiting_human { background: #fff1e6; color: #cf5614; }
  &.is-succeeded,
  &.is-completed,
  &.is-success { background: #eaf8f0; color: #1a8a4b; }
  &.is-failed { background: #fff0f0; color: #cf2a2a; }
  &.is-cancelled, &.is-stopped { background: #f2f4f7; color: #6b778c; }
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

.wb-dot,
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
  0%, 100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

.workbench-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

@media (max-height: 620px) {
  .workbench-body {
    overflow-y: auto;
  }
}

.wb-section {
  border: 1px solid #edf2f8;
  border-radius: 10px;
  background: #ffffff;
  padding: 11px 13px;

  &.is-collapsed-section {
    flex: 0 0 auto;
    min-height: 0;

    .wb-section-head {
      margin-bottom: 0;
    }
  }
}

.wb-section-artifacts {
  flex: 0 0 auto;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.wb-section-stages {
  flex: 1 1 0;
  min-height: 180px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.wb-section-cot {
  flex: 0 1 36%;
  min-height: 150px;
  max-height: 300px;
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
  gap: 10px;
  padding: 9px 13px;
  border: 0;
  background: transparent;
  cursor: pointer;
  text-align: left;
  flex-shrink: 0;
}

.wb-cot-heading {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
  font-size: 13px;
  color: #24354a;
  white-space: nowrap;
}

.wb-cot-spinner {
  color: #1d6fe2;
}

.wb-cot-spark {
  font-size: 12px;
  color: #6a44cc;
  line-height: 1;
}

.wb-cot-preview {
  min-width: 0;
  flex: 1;
  font-size: 12px;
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
  font-size: 12px;
  font-weight: 500;
  color: #2c74df;
  white-space: nowrap;
}

.wb-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
  flex-shrink: 0;

  h3 {
    margin: 0;
    font-size: 14px;
    font-weight: 600;
    color: #1e2e42;
    display: flex;
    align-items: center;
    gap: 6px;
    white-space: nowrap;
    flex-shrink: 0;
  }
}

.wb-section-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.wb-cot-head-live {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
  max-width: 100%;
  padding: 2px 8px;
  border-radius: 999px;
  background: #edf4ff;
  border: 1px solid #d2e4ff;
  color: #1e60cc;
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.4;
}

.wb-cot-head-live-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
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
  max-height: 210px;
  overflow-y: auto;
  padding-right: 2px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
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
  &.is-excel { background: #e8f7ee; color: #1a8a4b; }
  &.is-sup { background: #e8f1ff; color: #245fd6; }
  &.is-md { background: #ebf8f2; color: #18864b; }
  &.is-img { background: #f3ecff; color: #6c3fd1; }
  &.is-data { background: #fff7e6; color: #c76b00; }
  &.is-txt { background: #f1f4f9; color: #5c6e85; }
}

/* 执行阶段 */
.wb-stages-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.wb-stage-card {
  border: 1px solid #eef2f7;
  border-left: 3px solid #cbd7e8;
  border-radius: 8px;
  padding: 10px 12px;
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
  display: inline-flex;
  align-items: center;
  gap: 4px;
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
  gap: 7px;
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid #cfe2ff;
  background: #f5f9ff;
  flex-shrink: 0;
}

.wb-async-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12.5px;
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
  height: 6px;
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
  gap: 6px;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px dashed #d7e3f3;
  background: #fafcff;
}

.wb-async-event-item {
  font-size: 12px;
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
    font-size: 11px;
    color: #8a9bb3;
    flex-shrink: 0;
  }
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

/* 关键思考过程（CoT 文本） */
.wb-cot-stream {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 2px 13px 11px;
  border-top: 1px solid #edf2f8;
  background: #ffffff;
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
