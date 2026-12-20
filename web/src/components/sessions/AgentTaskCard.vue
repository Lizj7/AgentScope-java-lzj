<script setup>
import { computed } from 'vue'
import ErrorNotice from '../common/ErrorNotice.vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import HumanReviewPanel from './HumanReviewPanel.vue'
import { stageLabel, workflowErrorText } from '@/utils/display'
import { ArrowDown, Loading } from '@element-plus/icons-vue'
import { useAgentTaskCard } from '@/composables/sessions/useAgentTaskCard'

const STAGE_STATUS_LABELS = {
  succeeded: '已完成',
  running: '分析中',
  waiting_async_job: '后台处理中',
  waiting_human: '待确认',
  failed: '失败',
  stopped: '已暂停',
  cancelled: '已取消'
}

const props = defineProps({
  task: { type: Object, required: true },
  active: { type: Boolean, default: false },
  workbenchCollapsed: { type: Boolean, default: false },
  queuePosition: { type: Number, default: 0 },
  agentName: { type: String, default: '' },
  activeAsyncJob: { type: Object, default: null },
  toolNameMap: { type: Object, default: () => ({}) },
  stageNameMap: { type: Object, default: () => ({}) }
})

const emit = defineEmits(['refresh', 'select', 'cancel'])

const {
  busy,
  cancelling,
  error,
  reviewError,
  statusText,
  asyncJobProgress,
  asyncServiceEvents,
  canCancel,
  showHumanReview,
  stageSteps,
  elapsedDisplay,
  activeRunningTool,
  recentToolActions,
  hasTracePanel,
  traceSummaryText,
  traceExpanded,
  traceScrollRef,
  toggleTrace,
  onTraceScroll,
  handleReset,
  respond,
  handleCancel
} = useAgentTaskCard(props, emit)

const isShownInWorkbench = computed(() => props.active && !props.workbenchCollapsed)

const inspectBtnLabel = computed(() => {
  if (isShownInWorkbench.value) {
    return '已在右侧展示'
  }
  if (['running', 'queued', 'waiting_async_job', 'waiting_human'].includes(props.task?.status)) {
    return '查看进度 →'
  }
  return '查看成果 →'
})
</script>

<template>
  <div class="chat-task-unit" :data-task-id="task.id">
    <!-- 上段：无框极简「执行过程」折叠条（DeepSeek 风格左竖引导线 + 中文阶段摘要） -->
    <div v-if="hasTracePanel" class="task-trace-accordion">
      <button
        type="button"
        class="trace-toggle-bar"
        :class="{ 'is-running': ['running', 'waiting_async_job'].includes(task.status) }"
        :aria-expanded="traceExpanded"
        :title="traceSummaryText"
        @click="toggleTrace"
      >
        <span class="trace-toggle-left">
          <el-icon
            v-if="['running', 'waiting_async_job'].includes(task.status)"
            class="is-loading"
            :size="12"
          >
            <Loading />
          </el-icon>
          <span
            v-else-if="task.status === 'succeeded'"
            class="trace-status-check"
            aria-hidden="true"
          >
            ✓
          </span>
          <span
            v-else
            class="trace-status-dot"
            :class="`dot-${task.status}`"
            aria-hidden="true"
          />
          <span class="trace-summary-text">{{ traceSummaryText }}</span>
          <span v-if="elapsedDisplay" class="trace-elapsed">· {{ elapsedDisplay }}</span>
        </span>
        <span class="trace-toggle-right">
          <span>{{ traceExpanded ? '收起过程' : '展开过程' }}</span>
          <el-icon class="trace-arrow" :class="{ 'is-expanded': traceExpanded }" :size="12">
            <ArrowDown />
          </el-icon>
        </span>
      </button>

      <div
        v-if="traceExpanded"
        ref="traceScrollRef"
        class="trace-timeline-body"
        @scroll="onTraceScroll"
      >
        <div
          v-if="!stageSteps.length && task.status === 'running'"
          class="trace-empty-hint"
        >
          <el-icon class="is-loading" :size="12"><Loading /></el-icon>
          <span>
            {{
              activeRunningTool
                ? `正在调用 ${activeRunningTool}，准备首阶段分析…`
                : '正在初始化子智能体并准备首阶段分析…'
            }}
          </span>
        </div>
        <div
          v-else-if="!stageSteps.length && task.status === 'waiting_async_job'"
          class="trace-empty-hint"
        >
          <el-icon class="is-loading" :size="12"><Loading /></el-icon>
          <span>
            {{
              asyncJobProgress?.stageText
                ? asyncJobProgress.stageText
                : `${statusText}，正在等待后台服务返回…`
            }}
          </span>
        </div>

        <div
          v-for="stage in stageSteps"
          :key="stage.code"
          class="trace-stage-item"
          :class="`stage-${stage.status}`"
        >
          <div class="trace-stage-head">
            <span class="trace-stage-title-group">
              <span
                v-if="stage.status === 'succeeded'"
                class="trace-stage-check"
                aria-hidden="true"
              >
                ✓
              </span>
              <el-icon
                v-else-if="['running', 'waiting_async_job'].includes(stage.status)"
                class="is-loading trace-stage-spin"
                :size="11"
              >
                <Loading />
              </el-icon>
              <span
                v-else
                class="trace-stage-dot"
                :class="`dot-${stage.status}`"
                aria-hidden="true"
              />
              <span class="trace-stage-name">{{ stage.name }}</span>
              <span class="trace-stage-badge" :class="`is-${stage.status}`">
                {{ STAGE_STATUS_LABELS[stage.status] || stage.status }}
              </span>
            </span>
            <time v-if="stage.time" class="trace-stage-time">{{ stage.time }}</time>
          </div>

          <div v-if="stage.summary" class="trace-stage-summary">
            <MarkdownContent class="trace-stage-md" :content="stage.summary" />
          </div>
          <p v-else-if="stage.status === 'running'" class="trace-stage-pending">
            {{
              activeRunningTool
                ? `正在调用 ${activeRunningTool}…`
                : '正在执行本阶段分析…'
            }}
          </p>
          <p v-else-if="stage.status === 'waiting_async_job'" class="trace-stage-pending">
            {{
              asyncJobProgress?.stageText
                ? asyncJobProgress.stageText
                : '正在等待后台服务完成…'
            }}
          </p>
          <p v-else-if="stage.status === 'waiting_human'" class="trace-stage-pending">
            等待人工确认排查范围后继续执行
          </p>
        </div>

        <div
          v-if="asyncServiceEvents.length"
          class="trace-async-events"
          aria-label="后台服务事件"
        >
          <div
            v-for="item in asyncServiceEvents"
            :key="item.id"
            class="trace-async-event-row"
            :class="{ 'is-error': item.isError, 'is-completed': item.isCompleted }"
          >
            <span class="trace-async-event-title">{{ item.title }}</span>
            <span v-if="item.detail" class="trace-async-event-detail">{{ item.detail }}</span>
            <time v-if="item.time" class="trace-stage-time">{{ item.time }}</time>
          </div>
        </div>

        <div
          v-if="recentToolActions.length && (task.status === 'running' || !stageSteps.length)"
          class="trace-tool-flow"
          aria-label="近期工具动作"
        >
          <span class="trace-tool-label">近期动作</span>
          <span
            v-for="tool in recentToolActions"
            :key="tool.id"
            class="trace-tool-chip"
            :class="{ 'is-running': tool.running }"
          >
            <el-icon v-if="tool.running" class="is-loading" :size="10">
              <Loading />
            </el-icon>
            <span v-else class="trace-tool-done" aria-hidden="true">✓</span>
            <span>{{ tool.name }}</span>
          </span>
        </div>
      </div>
    </div>

    <!-- 下段：极简单层任务状态与入口卡片 -->
    <section
      class="chat-task-compact"
      :class="[`status-${task.status}`, { 'is-active-card': isShownInWorkbench }]"
      aria-label="智能体分析任务"
      @click="emit('select')"
    >
      <div
        v-if="task.status === 'running' || task.status === 'waiting_async_job'"
        class="card-running-progress"
        :class="{ 'is-determinate': task.status === 'waiting_async_job' && asyncJobProgress?.hasCount }"
        aria-hidden="true"
      >
        <div
          v-if="task.status === 'waiting_async_job' && asyncJobProgress?.hasCount"
          class="card-running-progress-fill"
          :style="{ width: `${asyncJobProgress.percent}%` }"
        />
      </div>
      <div class="compact-top-row">
        <div class="compact-meta">
          <span class="task-state-pill" :class="`is-${task.status}`">
            <el-icon
              v-if="['running', 'waiting_async_job'].includes(task.status)"
              class="is-loading"
              :size="12"
            >
              <Loading />
            </el-icon>
            {{ statusText }}
          </span>
          <strong class="compact-title" :title="task.title || task.id">
            {{ task.title || '子智能体分析任务' }}
          </strong>
          <span v-if="agentName" class="compact-agent-tag">{{ agentName }}</span>
          <span v-if="elapsedDisplay" class="compact-elapsed">耗时 {{ elapsedDisplay }}</span>
        </div>
        <div class="compact-actions" @click.stop>
          <button
            type="button"
            class="task-card-btn inspect-btn"
            :class="{ active: isShownInWorkbench }"
            @click="emit('select')"
          >
            {{ inspectBtnLabel }}
          </button>
          <button
            v-if="canCancel"
            type="button"
            class="task-card-btn cancel-btn"
            :disabled="cancelling"
            @click="handleCancel"
          >
            {{ task.status === 'queued' ? '取消排队' : '停止' }}
          </button>
        </div>
      </div>

      <div
        v-if="stageSteps.length && !['queued', 'cancelled'].includes(task.status)"
        class="compact-stage-strip"
        aria-label="阶段进度"
      >
        <template v-for="(step, idx) in stageSteps" :key="step.code">
          <span v-if="idx > 0" class="compact-step-sep" aria-hidden="true">›</span>
          <span class="compact-step-pill" :class="`step-${step.status}`" :title="step.name">
            <span v-if="step.status === 'succeeded'" class="compact-step-check" aria-hidden="true">
              ✓
            </span>
            <span v-else class="compact-step-dot" :class="`dot-${step.status}`" aria-hidden="true" />
            <span class="compact-step-name">{{ step.name }}</span>
          </span>
        </template>
      </div>

      <div
        v-if="task.status === 'waiting_async_job'"
        class="compact-async-progress"
        aria-label="后台服务实时进度"
      >
        <div class="compact-async-progress-meta">
          <span class="compact-async-stage">
            {{ asyncJobProgress?.stageText || '正在等待后台服务返回进度…' }}
          </span>
          <span v-if="asyncJobProgress?.hasCount" class="compact-async-count">
            {{ asyncJobProgress.countText }}
          </span>
        </div>
        <div v-if="asyncJobProgress?.hasCount" class="compact-async-bar" role="progressbar" :aria-valuenow="asyncJobProgress.percent" aria-valuemin="0" aria-valuemax="100">
          <span
            class="compact-async-bar-fill"
            :style="{ width: `${asyncJobProgress.percent}%` }"
          />
        </div>
      </div>

      <div
        v-if="['queued', 'cancelled', 'succeeded'].includes(task.status)"
        class="compact-sub-row"
      >
        <template v-if="task.status === 'queued'">
          <span class="compact-hint is-warn">
            并发槽位已满，已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，空出后自动启动
          </span>
        </template>
        <template v-else-if="task.status === 'cancelled'">
          <span class="compact-hint">排队任务已取消</span>
        </template>
        <template v-else-if="task.status === 'succeeded'">
          <span class="compact-done-hint">
            阶段摘要、完整推理与工作区产物已在右侧工作台就绪
          </span>
        </template>
      </div>

      <ErrorNotice
        v-if="error || task.lastRunError"
        :message="error || (task.lastRunError ? workflowErrorText(task.lastRunError) : '')"
        @click.stop
      />

      <div v-if="task.status === 'failed'" class="compact-retry-row" @click.stop>
        <button type="button" :disabled="busy" class="retryBtn" @click="handleReset">
          <img src="@/assets/images/modules/agent/reTry.svg" alt="" />
          重试分析任务
        </button>
      </div>

      <section v-if="showHumanReview" class="chat-review-stage" @click.stop>
        <header>
          {{ stageLabel(task.currentStage) }}
          <span class="task-state-pill is-waiting_human">待人工确认</span>
        </header>
        <HumanReviewPanel
          :key="task.pendingInteraction.id"
          compact
          :interaction="task.pendingInteraction"
          :busy="busy"
          :validation-error="reviewError"
          @submit="respond"
        />
      </section>
    </section>
  </div>
</template>

<style scoped lang="scss">
.chat-task-unit {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

/* 上段：DeepSeek 风格无框轻量折叠过程区 */
.task-trace-accordion {
  display: flex;
  flex-direction: column;
}

.trace-toggle-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  padding: 4px 6px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #64758b;
  font-size: 12px;
  line-height: 1.45;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;

  &.is-running {
    color: #2460c4;
  }

  &:hover {
    background: #f2f6fc;
    color: #254061;
  }
}

.trace-toggle-left {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.trace-status-check {
  color: #1ea85a;
  font-weight: 700;
  font-size: 11.5px;
  flex-shrink: 0;
}

.trace-status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-waiting_human { background: #ef6c00; }
  &.dot-failed { background: #df3232; }
}

.trace-summary-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
  font-weight: 500;
}

.trace-elapsed {
  color: #93a3b8;
  font-size: 11.5px;
  white-space: nowrap;
  flex-shrink: 0;
}

.trace-toggle-right {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 11.5px;
  color: #7e90a8;
  white-space: nowrap;
}

.trace-arrow {
  transition: transform 0.18s ease;

  &.is-expanded {
    transform: rotate(180deg);
  }
}

.trace-timeline-body {
  max-height: 240px;
  overflow-y: auto;
  overflow-x: hidden;
  margin: 2px 0 4px 8px;
  padding: 2px 6px 4px 12px;
  border-left: 2px solid #dfe8f5;
  display: flex;
  flex-direction: column;
  gap: 10px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.trace-empty-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #7c8da6;
  padding: 2px 0;
}

.trace-stage-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.trace-stage-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.trace-stage-title-group {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.trace-stage-check {
  color: #1ea85a;
  font-size: 11px;
  font-weight: 700;
  flex-shrink: 0;
}

.trace-stage-spin {
  color: #2678f3;
  flex-shrink: 0;
}

.trace-stage-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-waiting_async_job { background: #2678f3; }
  &.dot-waiting_human { background: #ef6c00; }
  &.dot-failed { background: #df3232; }
}

.trace-stage-name {
  font-size: 12.5px;
  font-weight: 600;
  color: #364962;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.trace-stage-badge {
  font-size: 11px;
  color: #8a9bb3;
  flex-shrink: 0;

  &.is-succeeded { color: #1b8c4e; }
  &.is-running,
  &.is-waiting_async_job { color: #1d6fe2; }
  &.is-waiting_human { color: #cf5614; }
  &.is-failed { color: #cf2a2a; }
}

.trace-stage-time {
  font-size: 11px;
  color: #9baac0;
  white-space: nowrap;
  flex-shrink: 0;
}

.trace-stage-summary {
  padding-left: 14px;
  font-size: 12px;
  color: #5c6e85;
  line-height: 1.65;
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;
}

.trace-stage-md {
  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    max-width: 100%;
    font-size: 12px;
    color: #5c6e85;
    line-height: 1.65;
    overflow-wrap: anywhere;
    word-break: break-word;
    p { margin: 2px 0; }
    ul, ol { margin: 2px 0; padding-left: 16px; }
    strong { color: #3d516a; font-weight: 600; }
    pre {
      margin: 4px 0;
      padding: 5px 8px;
      max-width: 100%;
      box-sizing: border-box;
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
      background: #f4f7fb;
      border-radius: 5px;
    }
    code {
      white-space: pre-wrap;
      word-break: break-word;
      overflow-wrap: anywhere;
    }
  }
}

.trace-stage-pending {
  margin: 0;
  padding-left: 14px;
  font-size: 12px;
  color: #8696ac;
  line-height: 1.5;
}

.trace-tool-flow {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  padding-top: 4px;
  border-top: 1px dashed #e6eef8;
}

.trace-tool-label {
  font-size: 11px;
  color: #93a3b8;
  margin-right: 2px;
}

.trace-tool-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #f3f6fb;
  color: #5a6d85;
  font-size: 11px;
  line-height: 1.45;

  &.is-running {
    background: #eaf3ff;
    color: #1c62d4;
    font-weight: 500;
  }
}

.trace-tool-done {
  color: #1ea85a;
  font-size: 10px;
  font-weight: 700;
}

/* 下段：极简单层任务卡片 */
.chat-task-compact {
  position: relative;
  overflow: hidden;
  border: 1px solid #e5ecf6;
  border-radius: 10px;
  background: #ffffff;
  padding: 11px 14px;
  cursor: pointer;
  transition: border-color 0.18s, box-shadow 0.18s, background-color 0.18s;

  &.status-running,
  &.status-waiting_async_job {
    border-color: #b7d2fc;
    background: linear-gradient(180deg, #f6faff 0%, #ffffff 42%);
    box-shadow: 0 2px 10px rgba(43, 107, 230, 0.08);
  }

  &:hover {
    border-color: #b7d2fc;
    background: #fcfdff;
  }

  &.is-active-card {
    border-color: #3b7eff;
    box-shadow: 0 2px 10px rgba(59, 126, 255, 0.12);
    background: #fbfdff;
  }
}

.card-running-progress {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 2.5px;
  background: #e6f0ff;
  overflow: hidden;

  &:not(.is-determinate)::after {
    content: '';
    position: absolute;
    top: 0;
    left: -38%;
    width: 38%;
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(90deg, rgba(43, 123, 243, 0.15), #2b7bf3, #52a4ff, rgba(43, 123, 243, 0.15));
    animation: cardProgressSlide 1.8s ease-in-out infinite;
  }
}

.card-running-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

@keyframes cardProgressSlide {
  0% {
    left: -38%;
  }
  100% {
    left: 100%;
  }
}

.compact-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.compact-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

.compact-title {
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2d3d;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 300px;
}

.compact-agent-tag {
  font-size: 11px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #f2f5fa;
  color: #5a6d85;
}

.compact-elapsed {
  font-size: 11.5px;
  color: #7c8da6;
  white-space: nowrap;
}

.task-state-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  white-space: nowrap;

  &.is-running,
  &.is-waiting_async_job {
    background: #e8f3ff;
    color: #1d6fe2;
  }
  &.is-queued {
    background: #fff7e6;
    color: #d46b08;
    border: 1px solid #ffd591;
  }
  &.is-waiting_human {
    background: #fff1e6;
    color: #cf5614;
  }
  &.is-succeeded {
    background: #eaf8f0;
    color: #1a8a4b;
  }
  &.is-failed {
    background: #fff0f0;
    color: #cf2a2a;
  }
  &.is-cancelled,
  &.is-stopped {
    background: #f2f4f7;
    color: #6b778c;
  }
}

.compact-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.task-card-btn {
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #365780;
  font-size: 12px;
  padding: 3px 9px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.15s;

  &:hover:not(:disabled) {
    border-color: #3b7eff;
    color: #1d6fe2;
  }
  &.active {
    background: #eef4ff;
    border-color: #3b7eff;
    color: #1d6fe2;
    font-weight: 500;
  }
  &.cancel-btn {
    border-color: #f3d4d4;
    color: #c73c3c;
    &:hover:not(:disabled) {
      background: #fff4f4;
      border-color: #e06c6c;
    }
  }
  &:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
}

.compact-stage-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 8px;
}

.compact-step-sep {
  font-size: 12px;
  color: #b7c4d6;
  user-select: none;
}

.compact-step-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 150px;
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 11.5px;
  line-height: 1.35;
  background: #f4f7fb;
  color: #5a6d85;
  border: 1px solid #e6edf7;

  &.step-succeeded {
    background: #eefaf3;
    border-color: #c9ebd7;
    color: #1a864a;
  }

  &.step-running,
  &.step-waiting_async_job {
    background: #e9f3ff;
    border-color: #b7d4ff;
    color: #1964d6;
    font-weight: 600;
  }

  &.step-waiting_human {
    background: #fff3e6;
    border-color: #ffd5a8;
    color: #cf5614;
  }

  &.step-failed {
    background: #fff1f1;
    border-color: #f6c8c8;
    color: #cf2a2a;
  }
}

.compact-step-check {
  font-size: 10.5px;
  font-weight: 700;
  flex-shrink: 0;
}

.compact-step-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running,
  &.dot-waiting_async_job {
    background: #2678f3;
    box-shadow: 0 0 0 2.5px rgba(38, 120, 243, 0.22);
    animation: cardStepPulse 1.4s ease-in-out infinite;
  }

  &.dot-waiting_human {
    background: #ef6c00;
  }

  &.dot-failed {
    background: #df3232;
  }
}

@keyframes cardStepPulse {
  0%, 100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

.compact-step-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.compact-async-progress {
  margin-top: 8px;
  padding: 7px 10px;
  border-radius: 7px;
  background: #f5f9ff;
  border: 1px solid #dbe8fb;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.compact-async-progress-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #385880;
  line-height: 1.4;
}

.compact-async-stage {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.compact-async-count {
  flex-shrink: 0;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

.compact-async-bar {
  width: 100%;
  height: 5px;
  border-radius: 999px;
  background: #e1ecfc;
  overflow: hidden;
}

.compact-async-bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

.trace-async-events {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-top: 4px;
  border-top: 1px dashed #e6eef8;
}

.trace-async-event-row {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: #51647e;
  line-height: 1.45;

  &.is-error {
    color: #cf2a2a;
  }

  &.is-completed {
    color: #1a8a4b;
  }
}

.trace-async-event-title {
  flex-shrink: 0;
  font-weight: 600;
}

.trace-async-event-detail {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.compact-sub-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
  font-size: 12px;
  color: #6b7c93;
  line-height: 1.5;
}

.compact-done-hint {
  color: #1a8a4b;
}

.compact-hint.is-warn {
  color: #ad5700;
}

.compact-retry-row {
  margin-top: 8px;
}

.chat-review-stage {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed #e6eef8;

  > header {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 13px;
    font-weight: 600;
    color: #22354d;
    margin-bottom: 8px;
  }
}
</style>
