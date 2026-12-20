<script setup>
import { computed } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { latestStageResults, stageLabel, workflowErrorText } from '@/utils/display'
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
  expanded: { type: Boolean, default: false },
  retrying: { type: Boolean, default: false },
  toolNameMap: { type: Object, default: () => ({}) },
  stageNameMap: { type: Object, default: () => ({}) }
})

const emit = defineEmits([
  'select',
  'focus-detail',
  'cancel',
  'retry',
  'focus-review',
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
  if (
    current === 0 &&
    ['running', 'waiting_human', WAITING_ASYNC_JOB_STATUS].includes(props.task?.status)
  ) {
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
    return doneAt ? `完成 ${doneAt}` : ''
  }
  const updatedAt = formatClockMinute(
    props.task?.updatedAtStr || props.task?.startedAtStr || props.task?.createdAtStr
  )
  return updatedAt ? `更新 ${updatedAt}` : ''
})

const taskFiles = computed(() =>
  (props.workspaceFiles ?? []).filter((file) => file.sessionId === props.task?.id)
)
</script>

<template>
  <article
    class="tb-card"
    :class="[`is-${task.status}`, { 'is-active': active }]"
    :title="expanded ? '单击切换选中，双击还原并聚焦进展' : '点击在中区查看执行阶段与思考过程'"
    @click="emit('select', task)"
    @dblclick="emit('focus-detail', task)"
  >
    <!-- 第 1 行：状态胶囊 + 任务标题 + 智能体徽标 -->
    <header class="tb-card-head">
      <span class="tb-status-pill" :class="`is-${task.status}`">
        <el-icon v-if="isRunning || isWaitingAsync" class="is-loading" :size="10">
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

    <!-- 第 2 行：紧凑进度条或单行状态摘要 -->
    <div v-if="isWaitingAsync" class="tb-progress-line is-async">
      <div class="tb-progress-top">
        <span class="tb-progress-label">
          {{ asyncJobProgress?.stageText || `${statusText}，等待后台服务返回…` }}
        </span>
        <span v-if="asyncJobProgress?.hasCount" class="tb-progress-num">
          {{ asyncJobProgress.countText }}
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

    <div v-else-if="isRunning" class="tb-progress-line is-running">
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

    <div v-else-if="isQueued" class="tb-summary-line is-queued">
      排队等待执行{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}
    </div>

    <div v-else-if="isWaitingHuman" class="tb-summary-line is-waiting">
      等待人工确认排查范围
    </div>

    <div
      v-else-if="isFailed"
      class="tb-summary-line is-failed"
      :title="errorSummary || '任务执行失败'"
    >
      {{ errorSummary || '任务执行失败，请重试' }}
    </div>

    <div v-else-if="isSucceeded" class="tb-summary-line is-done">
      <div class="tb-done-meta">
        <span>✓ 已完成 {{ stageSummary.completedCount || stageSummary.current || 1 }} 阶段</span>
        <div class="tb-bar is-done-bar">
          <span class="tb-bar-fill is-done-fill" style="width: 100%" />
        </div>
      </div>
    </div>

    <div v-else class="tb-summary-line is-muted">
      {{ statusText }} · {{ stageSummary.current }}/{{ stageSummary.total }} 阶段
    </div>

    <!-- 第 3 行：耗时/更新时间/产物数 + 关键快捷操作 -->
    <footer class="tb-card-foot">
      <div class="tb-time-meta">
        <span v-if="elapsedDisplay">{{ elapsedDisplay }}</span>
        <span v-if="elapsedDisplay && timestampText" class="tb-meta-sep">·</span>
        <span v-if="timestampText">{{ timestampText }}</span>
        <template v-if="taskFiles.length > 0">
          <span v-if="elapsedDisplay || timestampText" class="tb-meta-sep">·</span>
          <span class="tb-file-count">{{ taskFiles.length }} 产物</span>
        </template>
      </div>

      <div class="tb-card-actions" @click.stop @dblclick.stop>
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
          v-if="expanded"
          type="button"
          class="tb-btn is-focus"
          title="还原看板高度并聚焦中区详情"
          @click="emit('focus-detail', task)"
        >
          查看进展
        </button>
      </div>
    </footer>
  </article>
</template>

<style scoped lang="scss">
.tb-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 8px 10px;
  background: #ffffff;
  border: 1px solid #e6edf7;
  border-left: 3px solid #cbd7e8;
  border-radius: 8px;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease, background-color 0.15s ease;
  min-width: 0;

  &:hover {
    border-color: #bfd6ff;
    background: #f9fbff;
    box-shadow: 0 2px 8px rgba(27, 107, 239, 0.07);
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

  &.is-active {
    border-color: #3b7eff;
    background: #f2f7ff;
    box-shadow: 0 0 0 1px rgba(59, 126, 255, 0.16), 0 2px 8px rgba(27, 107, 239, 0.09);
  }
}

.tb-card-head {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.tb-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 10.5px;
  font-weight: 600;
  padding: 1px 6px;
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
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.3;
  color: #1c2b3e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-agent-tag {
  flex-shrink: 0;
  max-width: 96px;
  padding: 0 5px;
  border-radius: 4px;
  background: #eff4fb;
  color: #4b6180;
  font-size: 10.5px;
  line-height: 1.55;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-progress-line {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.tb-progress-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  font-size: 11px;
  line-height: 1.3;
  color: #365680;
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
  max-width: 116px;
  font-size: 10.5px;
  color: #3468b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tb-bar {
  position: relative;
  height: 4px;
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

  &.is-done-bar {
    width: 54px;
    flex-shrink: 0;
    background: #d8f2e3;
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

  &.is-done-fill {
    background: #1ea85a;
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

.tb-summary-line {
  font-size: 11px;
  line-height: 1.35;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;

  &.is-queued { color: #b45d06; }
  &.is-waiting { color: #c24e10; }
  &.is-failed { color: #c92a2a; }
  &.is-done { color: #197e46; }
  &.is-muted { color: #66758a; }
}

.tb-done-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.tb-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  min-width: 0;
}

.tb-time-meta {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: #7c8da6;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
}

.tb-meta-sep {
  color: #c2cddc;
}

.tb-file-count {
  color: #3a6bb5;
  font-weight: 500;
}

.tb-card-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.tb-btn {
  font-size: 11px;
  line-height: 1.2;
  padding: 2px 7px;
  border-radius: 5px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #3a5270;
  cursor: pointer;
  white-space: nowrap;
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

  &.is-focus {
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
