<script setup>
import { computed } from 'vue'
import { Download, Loading } from '@element-plus/icons-vue'
import { latestStageResults, stageLabel, workflowErrorText } from '@/utils/display'
import { fileBadge } from '@/utils/fileHelper'
import { useTaskElapsedTimer } from '@/composables/sessions/useTaskElapsedTimer'
import {
  WAITING_ASYNC_JOB_STATUS,
  getTaskStatusLabel,
  parseAsyncJobProgress
} from '@/composables/sessions/asyncJobUtils'
import {
  extractActiveRunningTool,
  formatClockMinute,
  normalizeStageStatus
} from '@/composables/sessions/sessionTaskUtils'

const TASK_STATUS_LABELS = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
  waiting_async_job: '后台处理中',
  waiting_human: '待确认',
  failed: '执行失败',
  pending: '等待执行',
  interrupted: '已中断',
  stopped: '已暂停',
  cancelled: '已取消',
  completed: '已完成',
  success: '已完成'
}

const DEFAULT_TOTAL_STAGES = 4

const props = defineProps({
  task: { type: Object, required: true },
  meta: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  active: { type: Boolean, default: false },
  retrying: { type: Boolean, default: false },
  toolNameMap: { type: Object, default: () => ({}) },
  stageNameMap: { type: Object, default: () => ({}) }
})

const emit = defineEmits([
  'select',
  'cancel',
  'retry',
  'focus-review',
  'preview-file',
  'download-file',
  'send-mail'
])

const { elapsedDisplay } = useTaskElapsedTimer({
  taskGetter: () => props.task
})

const queuePosition = computed(() => props.meta?.queuePosition || 0)
const agentName = computed(() => props.meta?.agentName || '')

const effectiveAsyncJob = computed(() => {
  if (props.task?.status !== WAITING_ASYNC_JOB_STATUS) {
    return null
  }
  return props.meta?.activeAsyncJob || props.task?.active_async_job || null
})

const asyncJobProgress = computed(() => parseAsyncJobProgress(effectiveAsyncJob.value))

const statusText = computed(() =>
  getTaskStatusLabel(
    props.task,
    TASK_STATUS_LABELS,
    queuePosition.value,
    effectiveAsyncJob.value
  )
)

const isSucceeded = computed(() =>
  ['succeeded', 'completed', 'success'].includes(props.task?.status)
)
const isRunning = computed(() => props.task?.status === 'running')
const isWaitingAsync = computed(() => props.task?.status === WAITING_ASYNC_JOB_STATUS)
const isQueued = computed(() => props.task?.status === 'queued')
const isWaitingHuman = computed(() => props.task?.status === 'waiting_human')
const isFailed = computed(() => props.task?.status === 'failed')

const stageSummary = computed(() => {
  const results = latestStageResults(props.task?.stageResults ?? [])
  const currentCode = props.task?.currentStage
  const total = Math.max(
    DEFAULT_TOTAL_STAGES,
    Number(props.task?.totalStages) || 0,
    results.length
  )
  let current = results.length
  if (current === 0 && ['running', 'waiting_human', WAITING_ASYNC_JOB_STATUS].includes(props.task?.status)) {
    current = 1
  }
  const completedCount = results.filter(
    (item) => normalizeStageStatus(item.status) === 'succeeded'
  ).length
  const currentName = currentCode
    ? props.stageNameMap?.[currentCode] ||
      results.find((item) => item.stageCode === currentCode)?.stageName ||
      stageLabel(currentCode)
    : ''
  const percent = total > 0 ? Math.min(100, Math.round((current / total) * 100)) : 0
  return {
    current,
    total,
    completedCount,
    currentName,
    percent
  }
})

const activeRunningTool = computed(() =>
  extractActiveRunningTool(props.task, props.toolNameMap)
)

const errorSummary = computed(() =>
  props.task?.lastRunError ? workflowErrorText(props.task.lastRunError) : ''
)

const timestampText = computed(() => {
  if (isSucceeded.value) {
    const doneAt = formatClockMinute(props.task?.finishedAtStr || props.task?.updatedAtStr)
    return doneAt ? `完成于 ${doneAt}` : ''
  }
  const updatedAt = formatClockMinute(
    props.task?.updatedAtStr || props.task?.startedAtStr || props.task?.createdAtStr
  )
  return updatedAt ? `更新于 ${updatedAt}` : ''
})

function artifactPriority(file) {
  const name = (file?.fileName || '').toLowerCase()
  if (name.endsWith('.pdf')) {
return 0
}
  if (name.endsWith('.xlsx') || name.endsWith('.xls')) {
return 1
}
  if (name.endsWith('.md')) {
return 2
}
  if (file?.category === 'SUPERVISOR_DOC') {
return 3
}
  return 4
}

const taskFiles = computed(() =>
  (props.workspaceFiles ?? [])
    .filter((file) => file.sessionId === props.task?.id)
    .sort((a, b) => artifactPriority(a) - artifactPriority(b))
)

const topFiles = computed(() => taskFiles.value.slice(0, 2))
const extraFilesCount = computed(() => Math.max(0, taskFiles.value.length - 2))
</script>

<template>
  <article
    class="tb-card"
    :class="[`is-${task.status}`, { 'is-active': active }]"
    @click="emit('select', task)"
  >
    <!-- 第 1 层：状态胶囊 + 标题 + 智能体标签 -->
    <header class="tb-card-head">
      <span class="tb-status-pill" :class="`is-${task.status}`">
        <el-icon v-if="isRunning || isWaitingAsync" class="is-loading" :size="11">
          <Loading />
        </el-icon>
        <span>{{ statusText }}</span>
      </span>
      <h4 class="tb-card-title" :title="task.title || task.id">
        {{ task.title || '子智能体分析任务' }}
      </h4>
      <span v-if="agentName" class="tb-agent-tag" :title="agentName">
        {{ agentName }}
      </span>
    </header>

    <!-- 第 2 层：实时进度与异常摘要区 -->
    <div v-if="isWaitingAsync" class="tb-progress-box is-async">
      <div class="tb-progress-top">
        <span class="tb-progress-label">
          {{ asyncJobProgress?.stageText || `${statusText}，等待后台服务返回…` }}
        </span>
        <span v-if="asyncJobProgress?.hasCount" class="tb-progress-num">
          {{ asyncJobProgress.countText }} ({{ asyncJobProgress.percent }}%)
        </span>
      </div>
      <div
        class="tb-bar"
        :class="{ 'is-indeterminate': !asyncJobProgress?.hasCount }"
        :role="asyncJobProgress?.hasCount ? 'progressbar' : undefined"
        :aria-valuenow="asyncJobProgress?.hasCount ? asyncJobProgress.percent : undefined"
        aria-valuemin="0"
        aria-valuemax="100"
      >
        <span
          v-if="asyncJobProgress?.hasCount"
          class="tb-bar-fill"
          :style="{ width: `${asyncJobProgress.percent}%` }"
        />
      </div>
    </div>

    <div v-else-if="isRunning" class="tb-progress-box is-running">
      <div class="tb-progress-top">
        <span class="tb-progress-label">
          阶段 {{ stageSummary.current }}/{{ stageSummary.total }}
          <template v-if="stageSummary.currentName"> · {{ stageSummary.currentName }}</template>
        </span>
        <span v-if="activeRunningTool" class="tb-tool-hint" :title="`正在调用 ${activeRunningTool}`">
          {{ activeRunningTool }}
        </span>
      </div>
      <div class="tb-bar">
        <span class="tb-bar-fill is-pulse" :style="{ width: `${stageSummary.percent}%` }" />
      </div>
    </div>

    <div v-else-if="isQueued" class="tb-summary-strip is-queued">
      已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，并发槽位释放后自动执行
    </div>

    <div v-else-if="isWaitingHuman" class="tb-summary-strip is-waiting">
      等待人工确认排查范围，请前往审核
    </div>

    <div
      v-else-if="isFailed"
      class="tb-summary-strip is-failed"
      :title="errorSummary || '任务执行失败'"
    >
      {{ errorSummary || '任务执行失败，请查看详情或重试' }}
    </div>

    <div v-else-if="isSucceeded" class="tb-summary-strip is-done">
      ✓ 已完成 {{ stageSummary.completedCount || stageSummary.current || 1 }} 个分析阶段
    </div>

    <div v-else class="tb-summary-strip is-muted">
      {{ statusText }} · 已记录 {{ stageSummary.current }} 个阶段
    </div>

    <!-- 第 3 层：时间元信息 + 快捷产物芯片 -->
    <div class="tb-meta-row">
      <div class="tb-time-meta">
        <span v-if="elapsedDisplay">耗时 {{ elapsedDisplay }}</span>
        <span v-if="elapsedDisplay && timestampText" class="tb-meta-sep">·</span>
        <span v-if="timestampText">{{ timestampText }}</span>
      </div>

      <div v-if="topFiles.length" class="tb-artifact-chips" @click.stop>
        <div
          v-for="file in topFiles"
          :key="file.target"
          class="tb-file-chip"
          :title="`${file.fileName}（点击预览）`"
          @click="emit('preview-file', file)"
        >
          <span class="tb-chip-badge" :class="fileBadge(file).cls">
            {{ fileBadge(file).text }}
          </span>
          <span class="tb-chip-name">{{ file.fileName }}</span>
          <button
            type="button"
            class="tb-chip-dl"
            :title="`下载 ${file.fileName}`"
            :aria-label="`下载 ${file.fileName}`"
            @click.stop="emit('download-file', file)"
          >
            <el-icon :size="12"><Download /></el-icon>
          </button>
        </div>
        <button
          v-if="extraFilesCount > 0"
          type="button"
          class="tb-file-more"
          title="查看本任务全部产物"
          @click="emit('select', task)"
        >
          +{{ extraFilesCount }}
        </button>
      </div>
    </div>

    <!-- 第 4 层：一键快捷操作栏 -->
    <footer class="tb-card-actions" @click.stop>
      <button
        v-if="isRunning || isWaitingAsync"
        type="button"
        class="tb-btn is-danger"
        @click="emit('cancel', task)"
      >
        停止
      </button>
      <button
        v-else-if="isQueued"
        type="button"
        class="tb-btn is-danger"
        @click="emit('cancel', task)"
      >
        取消排队
      </button>
      <template v-else-if="isWaitingHuman">
        <button
          type="button"
          class="tb-btn is-danger"
          @click="emit('cancel', task)"
        >
          停止
        </button>
        <button
          type="button"
          class="tb-btn is-warn"
          @click="emit('focus-review', task)"
        >
          去确认
        </button>
      </template>
      <button
        v-else-if="isFailed"
        type="button"
        class="tb-btn is-primary-solid"
        :disabled="retrying"
        @click="emit('retry', task)"
      >
        {{ retrying ? '重试中…' : '重试' }}
      </button>
      <button
        v-else-if="isSucceeded && taskFiles.length > 0"
        type="button"
        class="tb-btn"
        @click="emit('send-mail', { task, files: taskFiles })"
      >
        发邮件
      </button>

      <button
        type="button"
        class="tb-btn is-detail"
        @click="emit('select', task)"
      >
        查看详情 →
      </button>
    </footer>
  </article>
</template>

<style scoped lang="scss">
.tb-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding: 12px 13px;
  background: #ffffff;
  border: 1px solid #e6edf7;
  border-left: 3px solid #cbd7e8;
  border-radius: 10px;
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, background-color 0.16s ease;
  min-width: 0;

  &:hover {
    border-color: #bfd6ff;
    border-left-color: #3b7eff;
    box-shadow: 0 3px 12px rgba(27, 107, 239, 0.08);
  }

  &.is-active {
    border-color: #3b7eff;
    box-shadow: 0 0 0 1px rgba(59, 126, 255, 0.18), 0 3px 12px rgba(27, 107, 239, 0.1);
  }

  &.is-running,
  &.is-waiting_async_job {
    border-left-color: #2b7bf3;
  }

  &.is-queued {
    border-left-color: #e68a00;
  }

  &.is-waiting_human {
    border-left-color: #ef6c00;
  }

  &.is-succeeded,
  &.is-completed,
  &.is-success {
    border-left-color: #1ea85a;
  }

  &.is-failed,
  &.is-interrupted {
    border-left-color: #df3232;
  }
}

.tb-card-head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.tb-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 600;
  padding: 2px 7px;
  border-radius: 999px;
  white-space: nowrap;

  &.is-running,
  &.is-waiting_async_job { background: #e8f3ff; color: #1d6fe2; }
  &.is-queued { background: #fff7e6; color: #d46b08; }
  &.is-waiting_human { background: #fff1e6; color: #cf5614; }
  &.is-succeeded,
  &.is-completed,
  &.is-success { background: #eaf8f0; color: #1a8a4b; }
  &.is-failed,
  &.is-interrupted { background: #fff0f0; color: #cf2a2a; }
  &.is-cancelled,
  &.is-stopped,
  &.is-pending { background: #f2f4f7; color: #6b778c; }
}

.tb-card-title {
  margin: 0;
  flex: 1;
  min-width: 0;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.38;
  color: #1c2b3e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-agent-tag {
  flex-shrink: 0;
  max-width: 116px;
  padding: 1px 7px;
  border-radius: 6px;
  background: #f2f6fc;
  color: #4b6180;
  font-size: 11px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-progress-box {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 8px;
  background: #f5f9ff;
  border: 1px solid #d7e6ff;
}

.tb-progress-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #244b7d;
  min-width: 0;
}

.tb-progress-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

.tb-progress-num {
  flex-shrink: 0;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

.tb-tool-hint {
  flex-shrink: 0;
  max-width: 140px;
  font-size: 11px;
  color: #3468b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-bar {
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
    animation: tbBarSlide 1.8s ease-in-out infinite;
  }
}

.tb-bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;

  &.is-pulse {
    animation: tbBarPulse 2s ease-in-out infinite;
  }
}

@keyframes tbBarSlide {
  0% { left: -38%; }
  100% { left: 100%; }
}

@keyframes tbBarPulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.72; }
}

.tb-summary-strip {
  padding: 6px 9px;
  border-radius: 7px;
  font-size: 12px;
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;

  &.is-queued {
    background: #fff9ed;
    color: #b45d06;
    border: 1px solid #ffe4b5;
  }
  &.is-waiting {
    background: #fff4ea;
    color: #c24e10;
    border: 1px solid #ffd8b5;
  }
  &.is-failed {
    background: #fff3f3;
    color: #c92a2a;
    border: 1px solid #f7d0d0;
  }
  &.is-done {
    background: #f0faf4;
    color: #197e46;
    border: 1px solid #cdeedd;
  }
  &.is-muted {
    background: #f5f7fa;
    color: #66758a;
    border: 1px solid #e6ebf2;
  }
}

.tb-meta-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.tb-time-meta {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  color: #7c8da6;
  font-variant-numeric: tabular-nums;
}

.tb-meta-sep {
  color: #c2cddc;
}

.tb-artifact-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.tb-file-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 210px;
  padding: 2px 6px 2px 4px;
  border-radius: 6px;
  border: 1px solid #e2eaf5;
  background: #f8fbff;
  font-size: 11.5px;
  color: #304560;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease;

  &:hover {
    border-color: #4b8bff;
    background: #eef5ff;
  }
}

.tb-chip-badge {
  font-size: 10px;
  font-weight: 600;
  padding: 1px 5px;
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

.tb-chip-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

.tb-chip-dl {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  background: transparent;
  padding: 1px 2px;
  border-radius: 4px;
  color: #6a7f9c;
  cursor: pointer;
  flex-shrink: 0;

  &:hover {
    color: #1b6bef;
    background: #dcebff;
  }
}

.tb-file-more {
  border: 1px solid #dce5f2;
  background: #f4f7fb;
  color: #4c6280;
  font-size: 11px;
  font-weight: 600;
  padding: 2px 6px;
  border-radius: 6px;
  cursor: pointer;

  &:hover {
    border-color: #3b7eff;
    color: #1b6bef;
  }
}

.tb-card-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
  padding-top: 2px;
}

.tb-btn {
  font-size: 12px;
  line-height: 1.25;
  padding: 4px 10px;
  border-radius: 6px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #3a5270;
  cursor: pointer;
  transition: all 0.15s ease;

  &:hover:not(:disabled) {
    border-color: #3b7eff;
    color: #1b6bef;
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }

  &.is-danger {
    border-color: #f3cccc;
    color: #c73232;
    &:hover {
      background: #fff4f4;
      border-color: #e06c6c;
    }
  }

  &.is-warn {
    border-color: #ef6c00;
    background: #ef6c00;
    color: #ffffff;
    font-weight: 500;
    &:hover {
      background: #d85f00;
      border-color: #d85f00;
      color: #ffffff;
    }
  }

  &.is-primary-solid {
    border-color: #2b6be6;
    background: #2b6be6;
    color: #ffffff;
    font-weight: 500;
    &:hover:not(:disabled) {
      background: #1d5cd4;
      border-color: #1d5cd4;
      color: #ffffff;
    }
  }

  &.is-detail {
    border-color: #c7dcff;
    background: #eef5ff;
    color: #1961d4;
    font-weight: 500;
    &:hover {
      background: #dfeefe;
      border-color: #3b7eff;
    }
  }
}
</style>
