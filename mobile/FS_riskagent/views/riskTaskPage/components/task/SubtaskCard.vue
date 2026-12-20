<template>
  <div class="subtask-unit">
    <!-- 上段：统一「模型思考过程 · 共 N 条」折叠条（默认收起，按需点击展开） -->
    <div v-if="hasTraceBar" class="mobile-cot-section" @click.stop>
      <button
        type="button"
        class="mobile-cot-toggle"
        :class="{ 'is-running': isRunning }"
        :aria-expanded="cotExpanded"
        @click="toggleCot"
      >
        <div class="mobile-cot-left">
          <van-loading
            v-if="isRunning"
            size="13px"
            color="#1d6fe2"
            class="mobile-cot-spinner"
          />
          <span v-else class="mobile-cot-spark" aria-hidden="true">✦</span>
          <span class="mobile-cot-heading">模型思考过程</span>
          <span class="mobile-cot-count">共 {{ cotBlocks.length }} 条</span>
          <span v-if="!cotExpanded" class="mobile-cot-summary">{{ cotPreviewText }}</span>
        </div>
        <div class="mobile-cot-right">
          <span>{{ cotExpanded ? '收起思考' : '展开思考' }}</span>
          <van-icon :name="cotExpanded ? 'arrow-up' : 'arrow-down'" class="mobile-cot-arrow" />
        </div>
      </button>

      <div
        v-show="cotExpanded"
        ref="cotScrollRef"
        class="mobile-cot-body"
        @scroll="onCotScroll"
      >
        <div v-if="!cotBlocks.length" class="mobile-cot-empty">
          <van-loading v-if="isRunning" size="14px" color="#1d6fe2" />
          <span>{{ isRunning ? '模型正在思考分析中，等待输出推理过程…' : '暂无详细思考过程记录' }}</span>
        </div>
        <div v-for="entry in cotBlocks" :key="entry.id" class="mobile-cot-entry">
          <div class="mobile-cot-meta">
            <span class="mobile-cot-tag" :class="{ 'is-think': entry.isThinking }">
              {{ entry.isThinking ? '推理' : '说明' }}
            </span>
            <span v-if="entry.shortTime" class="mobile-cot-time">{{ entry.shortTime }}</span>
          </div>
          <MarkdownContent :content="entry.text" class="mobile-cot-md" />
        </div>
      </div>
    </div>

    <!-- 下段：精简子任务摘要卡片（左：状态+标题+智能体/耗时+阶段胶囊；右：快捷动作按钮） -->
    <section
      class="subtask-card"
      :class="[`status-${task.status}`, { 'is-active': active }]"
      @click="handleCardClick"
    >
      <div v-if="isActiveRunning" class="card-running-progress" aria-hidden="true" />

      <div class="card-main">
        <!-- 左侧任务摘要区 -->
        <div class="card-info">
          <div class="card-head-row">
            <span class="state-pill" :class="`is-${task.status}`">
              <van-loading
                v-if="isActiveRunning"
                size="12px"
                color="#1d6fe2"
                class="state-loading"
              />
              <span>{{ displayStatusText }}</span>
            </span>
            <div class="card-title">{{ task.title || '子智能体分析任务' }}</div>
          </div>

          <div class="card-meta-row">
            <span v-if="agentName" class="agent-name">{{ agentName }}</span>
            <span v-if="compactElapsed" class="card-elapsed">耗时 {{ compactElapsed }}</span>
          </div>
        </div>

        <!-- 右侧按状态区分的快捷操作区 -->
        <div class="card-right-actions" @click.stop>
          <!-- 分析中 / 后台异步排查中：阶段X/4 + 停止 -->
          <template v-if="isActiveRunning">
            <button
              type="button"
              class="action-btn is-stage"
              @click="$emit('open-progress', task)"
            >
              阶段{{ stageProgress.text }}
            </button>
            <button
              type="button"
              class="action-btn is-danger"
              @click="$emit('cancel', task)"
            >
              停止
            </button>
          </template>

          <!-- 已完成：工作产物（直达进度概览页） -->
          <template v-else-if="isCompleted">
            <button
              type="button"
              class="action-btn is-artifact"
              @click="$emit('open-artifacts', task)"
            >
              工作产物
            </button>
          </template>

          <!-- 待人工确认：阶段X/4 + 去审核 -->
          <template v-else-if="isWaitingHuman">
            <button
              type="button"
              class="action-btn is-stage"
              @click="$emit('open-progress', task)"
            >
              阶段{{ stageProgress.text }}
            </button>
            <button
              type="button"
              class="action-btn is-warn"
              @click="$emit('review', task)"
            >
              去审核
            </button>
          </template>

          <!-- 排队中：取消 -->
          <template v-else-if="isQueued">
            <button
              type="button"
              class="action-btn is-danger"
              @click="$emit('cancel', task)"
            >
              取消
            </button>
          </template>

          <!-- 执行失败：阶段X/4 + 重试 -->
          <template v-else-if="isFailed">
            <button
              type="button"
              class="action-btn is-stage"
              @click="$emit('open-progress', task)"
            >
              阶段{{ stageProgress.text }}
            </button>
            <button
              type="button"
              class="action-btn is-primary"
              @click="$emit('retry', task)"
            >
              重试
            </button>
          </template>

          <!-- 已终止/其他：执行查看 -->
          <template v-else>
            <button
              type="button"
              class="action-btn is-stage"
              @click="$emit('open-progress', task)"
            >
              执行查看
            </button>
          </template>
        </div>
      </div>

      <!-- 后台异步作业实时进度条（waiting_async_job） -->
      <div v-if="isWaitingAsyncJob" class="async-progress-box">
        <div class="async-progress-head">
          <span class="async-progress-label">
            {{ asyncJobProgress?.stageText || `${displayStatusText}，等待后台服务返回…` }}
          </span>
          <span v-if="asyncJobProgress?.hasCount" class="async-progress-num">
            {{ asyncJobProgress.countText }}
          </span>
        </div>
        <div
          class="async-progress-bar"
          :class="{ 'is-indeterminate': !asyncJobProgress?.hasCount }"
        >
          <span
            v-if="asyncJobProgress?.hasCount"
            class="async-progress-fill"
            :style="{ width: `${asyncJobProgress.percent}%` }"
          />
        </div>
      </div>

      <!-- 阶段进度胶囊链（紧凑单行/换行展示） -->
      <div
        v-if="stageSteps.length && !isQueued"
        class="stage-pills-strip"
      >
        <span
          v-for="step in stageSteps"
          :key="step.code"
          class="stage-pill"
          :class="`step-${step.status}`"
        >
          <span v-if="step.status === 'succeeded'" class="stage-pill-check">✓</span>
          <span v-else class="stage-pill-dot" :class="`dot-${step.status}`" />
          <span class="stage-pill-name">{{ step.name }}</span>
        </span>
      </div>

      <!-- 排队提示 -->
      <div v-if="isQueued" class="card-sub">
        <span class="sub-warn">
          并发槽位已满，已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，空出后自动启动
        </span>
      </div>

      <div v-if="errorText" class="card-error">{{ errorText }}</div>

      <!-- 待人工确认提示条 -->
      <div
        v-if="isWaitingHuman && task.pendingInteraction"
        class="review-banner"
        @click.stop="$emit('review', task)"
      >
        <div class="review-banner-left">
          <span class="review-dot" />
          <span>当前阶段等待人工确认，请前往审核</span>
        </div>
        <span class="review-banner-action">
          去审核
          <van-icon name="arrow" />
        </span>
      </div>
    </section>
  </div>
</template>

<script setup>
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import { useSubtaskCardView } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useSubtaskCardView';

const props = defineProps({
  task: {
    type: Object,
    required: true,
  },
  active: {
    type: Boolean,
    default: false,
  },
  queuePosition: {
    type: Number,
    default: 0,
  },
  agentName: {
    type: String,
    default: '',
  },
  activeAsyncJob: {
    type: Object,
    default: null,
  },
  stageNameMap: {
    type: Object,
    default: () => ({}),
  },
  toolNameMap: {
    type: Object,
    default: () => ({}),
  },
});

const emit = defineEmits([
  'open-progress',
  'open-artifacts',
  'cancel',
  'retry',
  'review',
]);

const {
  isRunning,
  isWaitingAsyncJob,
  isActiveRunning,
  isCompleted,
  isWaitingHuman,
  isQueued,
  isFailed,
  asyncJobProgress,
  compactElapsed,
  displayStatusText,
  stageSteps,
  stageProgress,
  cotBlocks,
  cotPreviewText,
  hasTraceBar,
  cotExpanded,
  cotScrollRef,
  errorText,
  onCotScroll,
  toggleCot,
} = useSubtaskCardView(props);

// 点击卡片主体时：排队中不跳转，其余直达子标题执行进度页
function handleCardClick() {
  if (isQueued.value) return;
  emit('open-progress', props.task);
}
</script>

<style scoped lang="scss">
.subtask-unit {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

/* 上段：单行无框执行过程折叠条 */
.mobile-cot-section {
  display: flex;
  flex-direction: column;
}

.mobile-cot-toggle {
  width: 100%;
  border: 1px solid #e6edf7;
  border-radius: 12px;
  background: #f8fafd;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  color: #3f5571;
  font-size: 21px;
  line-height: 28px;
  text-align: left;

  &.is-running {
    color: #1d6fe2;
    border-color: #cfe2ff;
    background: #f5f9ff;
  }
}

.mobile-cot-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.mobile-cot-spinner {
  flex-shrink: 0;
  display: inline-flex;
}

.mobile-cot-spark {
  font-size: 20px;
  color: #6a44cc;
  flex-shrink: 0;
  line-height: 1;
}

.mobile-cot-heading {
  font-weight: 600;
  color: #2c3e55;
  white-space: nowrap;
  flex-shrink: 0;
}

.mobile-cot-count {
  font-size: 19px;
  padding: 0 8px;
  border-radius: 999px;
  background: #edf2f9;
  color: #516680;
  line-height: 26px;
  flex-shrink: 0;
}

.mobile-cot-summary {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
  flex: 1;
  font-size: 20px;
  color: #6b7d94;
}

.mobile-cot-elapsed {
  flex-shrink: 0;
  font-size: 21px;
  color: #8c9db5;
  white-space: nowrap;
}

.mobile-cot-right {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  font-size: 21px;
  color: #7c8ea6;
  white-space: nowrap;
}

.mobile-cot-arrow {
  font-size: 20px;
}

.mobile-cot-body {
  margin: 6px 0 4px 10px;
  padding: 4px 8px 4px 18px;
  border-left: 4px solid #dce6f5;
  max-height: 280px;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.mobile-cot-empty {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 22px;
  color: #7c8ea6;
  padding: 6px 0;
}

.mobile-cot-entry {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.mobile-cot-meta {
  display: flex;
  align-items: center;
  gap: 10px;
}

.mobile-cot-tag {
  font-size: 19px;
  font-weight: 600;
  padding: 1px 10px;
  border-radius: 6px;
  background: #edf3fb;
  color: #4a6890;

  &.is-think {
    background: #f2edff;
    color: #6a44cc;
  }
}

.mobile-cot-time {
  font-size: 19px;
  color: #9aa9bc;
}

.mobile-cot-md {
  font-size: 23px;
  color: #5c6e85;
  line-height: 34px;
  word-break: break-word;
  overflow-wrap: anywhere;

  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    font-size: 23px;
    color: #5c6e85;
    line-height: 34px;
    p {
      margin: 4px 0;
    }
  }
}

/* 下段：精简子任务卡片 */
.subtask-card {
  position: relative;
  overflow: hidden;
  width: 100%;
  box-sizing: border-box;
  background: rgba(255, 255, 255, 0.96);
  border: 2px solid #dce9fc;
  border-radius: 18px;
  padding: 18px 20px;
  box-shadow: 0 4px 14px rgba(59, 126, 255, 0.08);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;

  &.status-running,
  &.status-waiting_async_job {
    border-color: #b7d2fc;
    background: linear-gradient(180deg, #f6faff 0%, #ffffff 35%);
  }

  &.is-active {
    border-color: #3b7eff;
    box-shadow: 0 4px 16px rgba(59, 126, 255, 0.16);
  }
}

.card-running-progress {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 5px;
  background: #e6f0ff;
  overflow: hidden;

  &::after {
    content: '';
    position: absolute;
    top: 0;
    left: -38%;
    width: 38%;
    height: 100%;
    border-radius: 999px;
    background: linear-gradient(
      90deg,
      rgba(43, 123, 243, 0.15),
      #2b7bf3,
      #52a4ff,
      rgba(43, 123, 243, 0.15)
    );
    animation: mobileCardProgressSlide 1.8s ease-in-out infinite;
  }
}

@keyframes mobileCardProgressSlide {
  0% {
    left: -38%;
  }
  100% {
    left: 100%;
  }
}

.card-main {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}

.card-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.card-head-row {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.state-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
  font-size: 20px;
  font-weight: 600;
  padding: 3px 12px;
  border-radius: 999px;
  white-space: nowrap;

  .state-loading {
    display: inline-flex;
  }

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
  &.is-succeeded,
  &.is-completed,
  &.is-success {
    background: #eaf8f0;
    color: #1a8a4b;
  }
  &.is-failed,
  &.is-interrupted {
    background: #fff0f0;
    color: #cf2a2a;
  }
  &.is-cancelled,
  &.is-stopped,
  &.is-pending {
    background: #f2f4f7;
    color: #6b778c;
  }
}

.card-title {
  flex: 1;
  min-width: 0;
  font-family: PingFangSC-Semibold;
  font-size: 25px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 34px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-meta-row {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 20px;
  color: #7c8ea6;
  line-height: 26px;
}

.agent-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 240px;
}

.card-elapsed {
  white-space: nowrap;
  flex-shrink: 0;
}

/* 右侧按钮区 */
.card-right-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  padding-top: 2px;
}

.action-btn {
  padding: 8px 14px;
  border-radius: 10px;
  font-size: 21px;
  font-weight: 500;
  line-height: 26px;
  white-space: nowrap;
  cursor: pointer;

  &.is-stage {
    border: 1px solid #c7daf8;
    background: #f5f9ff;
    color: #1d6fe2;
  }

  &.is-artifact {
    border: 1px solid #c7daf8;
    background: #f5f9ff;
    color: #1d6fe2;
  }

  &.is-danger {
    border: 1px solid #f5c6c6;
    background: #fff8f8;
    color: #cf2a2a;
  }

  &.is-warn {
    border: 1px solid #ffd5a8;
    background: #fff4e6;
    color: #cf5614;
  }

  &.is-primary {
    border: 1px solid #2a7aff;
    background: #2a7aff;
    color: #ffffff;
  }
}

.async-progress-box {
  margin-top: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f5f9ff;
  border: 1px solid #cfe2ff;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.async-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 21px;
  color: #244b7d;
}

.async-progress-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

.async-progress-num {
  flex-shrink: 0;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

.async-progress-bar {
  position: relative;
  height: 8px;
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
    animation: mobileCardProgressSlide 1.8s ease-in-out infinite;
  }
}

.async-progress-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

/* 底部阶段进度胶囊 */
.stage-pills-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}

.stage-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 220px;
  padding: 3px 12px;
  border-radius: 999px;
  font-size: 20px;
  line-height: 26px;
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

.stage-pill-check {
  font-size: 19px;
  font-weight: 700;
  flex-shrink: 0;
}

.stage-pill-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running,
  &.dot-waiting_async_job {
    background: #2678f3;
    box-shadow: 0 0 0 4px rgba(38, 120, 243, 0.22);
    animation: mobileStagePulse 1.4s ease-in-out infinite;
  }

  &.dot-waiting_human {
    background: #ef6c00;
  }

  &.dot-failed {
    background: #df3232;
  }
}

@keyframes mobileStagePulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

.stage-pill-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-sub {
  margin-top: 10px;
  font-size: 22px;
  line-height: 30px;

  .sub-warn {
    color: #ad5700;
  }
}

.card-error {
  margin-top: 10px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #fff2f2;
  border: 1px solid #ffd6d6;
  color: #cf2a2a;
  font-size: 22px;
  line-height: 30px;
  word-break: break-word;
}

.review-banner {
  margin-top: 12px;
  padding: 12px 16px;
  border-radius: 12px;
  background: linear-gradient(90deg, #fff5eb 0%, #ffecd9 100%);
  border: 1px solid #ffd8b5;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #b54708;
  font-size: 22px;
  font-weight: 600;
}

.review-banner-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.review-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #ef6c00;
  flex-shrink: 0;
}

.review-banner-action {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  color: #cf5614;
}
</style>
