<template>
  <div class="subtask-unit">
    <!-- 上段：无框 DeepSeek 风格「模型思考过程 (CoT)」区（首页直接输出 CoT，运行中默认展开） -->
    <div v-if="hasCotPanel" class="mobile-cot-section" @click.stop>
      <div
        class="mobile-cot-toggle"
        :class="{ 'is-running': task.status === 'running' }"
        @click="toggleCot"
      >
        <div class="mobile-cot-left">
          <span class="mobile-cot-title">模型思考过程</span>
          <span class="mobile-cot-count">{{ cotBlocks.length }}</span>
          <span v-if="cotLiveStatusText" class="mobile-cot-live">
            <van-loading size="12px" color="#1d6fe2" />
            <span class="mobile-cot-live-text">{{ cotLiveStatusText }}</span>
          </span>
        </div>
        <div class="mobile-cot-right">
          <span>{{ cotExpanded ? '收起' : '展开' }}</span>
          <van-icon :name="cotExpanded ? 'arrow-up' : 'arrow-down'" class="mobile-cot-arrow" />
        </div>
      </div>

      <div
        v-show="cotExpanded"
        ref="cotScrollRef"
        class="mobile-cot-body"
        @scroll="onCotScroll"
      >
        <div v-if="!cotBlocks.length && task.status === 'running'" class="mobile-cot-empty">
          <van-loading size="14px" color="#1d6fe2" />
          <span>模型正在思考分析中，等待输出推理过程…</span>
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

    <!-- 下段：任务状态与各阶段 Summary 卡片 -->
    <section
      class="subtask-card"
      :class="[`status-${task.status}`, { 'is-active': active }]"
      @click="$emit('select', task)"
    >
      <div v-if="task.status === 'running'" class="card-running-progress" aria-hidden="true" />

      <div class="card-top">
        <span class="state-pill" :class="`is-${task.status}`">
          <van-loading
            v-if="task.status === 'running'"
            size="14px"
            color="#1d6fe2"
            class="state-loading"
          />
          <span>{{ displayStatusText }}</span>
        </span>
        <span v-if="agentName" class="agent-tag">{{ agentName }}</span>
        <span v-if="elapsedDisplay" class="card-elapsed">{{ elapsedDisplay }}</span>
        <span class="inspect-link" @click.stop="$emit('select', task)">
          <span>工作台</span>
          <van-icon name="arrow" class="inspect-arrow" />
        </span>
      </div>

      <div class="card-title">{{ task.title || '子智能体分析任务' }}</div>

      <!-- 阶段进度胶囊链 -->
      <div
        v-if="stageSteps.length && !['queued', 'cancelled'].includes(task.status)"
        class="stage-pills-strip"
      >
        <template v-for="(step, idx) in stageSteps" :key="step.code">
          <span v-if="idx > 0" class="stage-pill-sep">›</span>
          <span class="stage-pill" :class="`step-${step.status}`">
            <span v-if="step.status === 'succeeded'" class="stage-pill-check">✓</span>
            <span v-else class="stage-pill-dot" :class="`dot-${step.status}`" />
            <span class="stage-pill-name">{{ step.name }}</span>
          </span>
        </template>
      </div>

      <!-- 排队 / 取消提示 -->
      <div v-if="task.status === 'queued' || task.status === 'cancelled'" class="card-sub">
        <span v-if="task.status === 'queued'" class="sub-warn">
          并发槽位已满，已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，空出后自动启动
        </span>
        <span v-else class="sub-muted">该子任务已取消</span>
      </div>

      <!-- 首页阶段 Summary 直出区（默认展示每个阶段的中文 summary，可一键收起） -->
      <div v-if="hasStagesPanel" class="card-stages-panel" @click.stop>
        <div class="card-stages-head" @click="toggleStages">
          <span class="card-stages-heading">
            执行阶段摘要
            <span class="card-stages-count">{{ stageSteps.length }}</span>
          </span>
          <span class="card-stages-toggle">
            <span>{{ stagesExpanded ? '收起' : '展开' }}</span>
            <van-icon :name="stagesExpanded ? 'arrow-up' : 'arrow-down'" />
          </span>
        </div>

        <div
          v-show="stagesExpanded"
          ref="stagesScrollRef"
          class="card-stages-list"
          @scroll="onStagesScroll"
        >
          <div
            v-for="stage in stageSteps"
            :key="stage.code"
            class="card-stage-row"
            :class="`stage-${stage.status}`"
          >
            <div class="card-stage-row-head">
              <div class="card-stage-row-title">
                <span v-if="stage.status === 'succeeded'" class="stage-row-check">✓</span>
                <van-loading
                  v-else-if="stage.status === 'running'"
                  size="13px"
                  color="#1d6fe2"
                  class="stage-row-loading"
                />
                <span v-else class="stage-row-dot" :class="`dot-${stage.status}`" />
                <span class="stage-row-name">{{ stage.name }}</span>
              </div>
              <div class="card-stage-row-meta">
                <span v-if="stage.time" class="stage-row-time">{{ stage.time }}</span>
                <span class="stage-row-status" :class="`is-${stage.status}`">
                  {{ statusText(stage.status) }}
                </span>
              </div>
            </div>

            <div v-if="stage.summary" class="card-stage-summary">
              <MarkdownContent :content="stage.summary" class="card-stage-md" />
            </div>
            <p v-else-if="stage.status === 'running'" class="card-stage-pending">
              正在执行本阶段分析…
            </p>
            <p v-else-if="stage.status === 'waiting_human'" class="card-stage-pending">
              等待人工确认排查范围后继续执行
            </p>
          </div>
        </div>
      </div>

      <div v-if="errorText" class="card-error">{{ errorText }}</div>

      <!-- 待人工确认提示条（点击打开移动端人工确认抽屉） -->
      <div
        v-if="task.pendingInteraction"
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

      <!-- 快捷操作区 -->
      <div v-if="canCancel || task.status === 'failed'" class="card-actions" @click.stop>
        <button
          v-if="canCancel"
          type="button"
          class="card-btn is-danger"
          @click="$emit('cancel', task)"
        >
          {{ task.status === 'queued' ? '取消排队' : '停止任务' }}
        </button>
        <button
          v-if="task.status === 'failed'"
          type="button"
          class="card-btn is-primary"
          @click="$emit('retry', task)"
        >
          重试分析任务
        </button>
      </div>
    </section>
  </div>
</template>

<script setup>
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import { useSubtaskCardView } from '@/pages/FS_riskagent/composables/riskTaskPage/useSubtaskCardView';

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
  stageNameMap: {
    type: Object,
    default: () => ({}),
  },
});

defineEmits(['select', 'cancel', 'retry', 'review']);

const {
  statusText,
  elapsedDisplay,
  displayStatusText,
  canCancel,
  stageSteps,
  cotBlocks,
  cotLiveStatusText,
  hasCotPanel,
  hasStagesPanel,
  cotExpanded,
  stagesExpanded,
  cotScrollRef,
  stagesScrollRef,
  errorText,
  onCotScroll,
  onStagesScroll,
  toggleCot,
  toggleStages,
} = useSubtaskCardView(props);
</script>

<style scoped lang="scss">
.subtask-unit {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 上段：无框 DeepSeek 风格 CoT 思考区 */
.mobile-cot-section {
  display: flex;
  flex-direction: column;
}

.mobile-cot-toggle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 4px;
  color: #5b6d85;
  font-size: 23px;
  line-height: 32px;

  &.is-running {
    color: #2460c4;
  }
}

.mobile-cot-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.mobile-cot-title {
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
}

.mobile-cot-count {
  font-size: 20px;
  padding: 0 10px;
  border-radius: 999px;
  background: rgba(235, 242, 252, 0.9);
  color: #4f6785;
  line-height: 30px;
  flex-shrink: 0;
}

.mobile-cot-live {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  padding: 2px 12px;
  border-radius: 999px;
  background: #eaf3ff;
  border: 1px solid #cfe2ff;
  color: #1d6fe2;
  font-size: 20px;
  line-height: 28px;
}

.mobile-cot-live-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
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
  font-size: 21px;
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

/* 下段：任务状态与阶段 Summary 卡片 */
.subtask-card {
  position: relative;
  overflow: hidden;
  width: 100%;
  box-sizing: border-box;
  background: rgba(255, 255, 255, 0.95);
  border: 2px solid #e2ecfb;
  border-radius: 18px;
  padding: 20px 22px;
  box-shadow: 0 4px 14px rgba(59, 126, 255, 0.08);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;

  &.status-running {
    border-color: #b7d2fc;
    background: linear-gradient(180deg, #f6faff 0%, #ffffff 30%);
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

.card-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 10px;
}

.state-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 22px;
  font-weight: 600;
  padding: 4px 14px;
  border-radius: 999px;
  white-space: nowrap;

  .state-loading {
    display: inline-flex;
  }

  &.is-running {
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

.agent-tag {
  font-size: 20px;
  padding: 3px 12px;
  border-radius: 999px;
  background: #f2f5fa;
  color: #5a6d85;
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-elapsed {
  font-size: 20px;
  color: #7c8ea6;
  white-space: nowrap;
}

.inspect-link {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 22px;
  color: #2a7aff;
  font-weight: 500;
  flex-shrink: 0;

  .inspect-arrow {
    font-size: 22px;
  }
}

.card-title {
  font-family: PingFangSC-Semibold;
  font-size: 28px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 38px;
  word-break: break-all;
  margin-bottom: 10px;
}

.stage-pills-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.stage-pill-sep {
  font-size: 22px;
  color: #b7c4d6;
}

.stage-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 240px;
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 21px;
  line-height: 28px;
  background: #f4f7fb;
  color: #5a6d85;
  border: 1px solid #e6edf7;

  &.step-succeeded {
    background: #eefaf3;
    border-color: #c9ebd7;
    color: #1a864a;
  }

  &.step-running {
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
  font-size: 20px;
  font-weight: 700;
  flex-shrink: 0;
}

.stage-pill-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running {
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
  font-size: 23px;
  line-height: 32px;
  color: #6b7c93;

  .sub-warn {
    color: #ad5700;
  }
  .sub-muted {
    color: #8c99ab;
  }
}

/* 首页阶段 Summary 直出区 */
.card-stages-panel {
  margin-top: 8px;
  padding-top: 12px;
  border-top: 1px solid #edf2f9;
}

.card-stages-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.card-stages-heading {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 24px;
  font-weight: 600;
  color: #2c3e55;
}

.card-stages-count {
  font-size: 20px;
  font-weight: 500;
  padding: 0 10px;
  border-radius: 999px;
  background: #f0f4fa;
  color: #516680;
  line-height: 28px;
}

.card-stages-toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 21px;
  color: #2a7aff;
}

.card-stages-list {
  max-height: 460px;
  overflow-y: auto;
  overflow-x: hidden;
  padding-left: 16px;
  margin-left: 6px;
  border-left: 3px solid #e2ebf7;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-stage-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.card-stage-row-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.card-stage-row-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.stage-row-check {
  color: #1ea85a;
  font-size: 21px;
  font-weight: 700;
  flex-shrink: 0;
}

.stage-row-loading {
  display: inline-flex;
  flex-shrink: 0;
}

.stage-row-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-waiting_human {
    background: #ef6c00;
  }
  &.dot-failed {
    background: #df3232;
  }
}

.stage-row-name {
  font-size: 24px;
  font-weight: 600;
  color: #1f2f42;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-stage-row-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  white-space: nowrap;
}

.stage-row-time {
  font-size: 20px;
  color: #93a3b8;
}

.stage-row-status {
  font-size: 21px;
  font-weight: 600;
  color: #7c8ea6;

  &.is-succeeded {
    color: #1b8c4e;
  }
  &.is-running {
    color: #1d6fe2;
  }
  &.is-waiting_human {
    color: #cf5614;
  }
  &.is-failed {
    color: #cf2a2a;
  }
}

.card-stage-summary {
  padding-left: 22px;
  font-size: 24px;
  color: #465870;
  line-height: 36px;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.card-stage-md {
  :deep(.markdown-content) {
    background: transparent !important;
    padding: 0 !important;
    font-size: 24px;
    color: #465870;
    line-height: 36px;
    p {
      margin: 4px 0;
    }
    ul,
    ol {
      margin: 4px 0;
      padding-left: 28px;
    }
  }
}

.card-stage-pending {
  margin: 0;
  padding-left: 22px;
  font-size: 22px;
  color: #8293aa;
  line-height: 32px;
}

.card-error {
  margin-top: 10px;
  padding: 12px 14px;
  background: #fff5f5;
  border-radius: 10px;
  font-size: 22px;
  line-height: 30px;
  color: #cf2a2a;
  word-break: break-all;
}

.review-banner {
  margin-top: 14px;
  padding: 14px 18px;
  background: linear-gradient(90deg, #fff5eb 0%, #ffecd9 100%);
  border: 1px solid #ffd8b5;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;

  .review-banner-left {
    display: flex;
    align-items: center;
    gap: 10px;
    font-size: 24px;
    font-weight: 500;
    color: #b54708;
  }

  .review-dot {
    width: 14px;
    height: 14px;
    border-radius: 50%;
    background: #f79009;
    flex-shrink: 0;
  }

  .review-banner-action {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    font-size: 24px;
    font-weight: 600;
    color: #d45b00;
    flex-shrink: 0;
  }
}

.card-actions {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #edf2f9;
  display: flex;
  justify-content: flex-end;
  gap: 14px;
}

.card-btn {
  padding: 8px 20px;
  border-radius: 10px;
  font-size: 23px;
  line-height: 30px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #365780;

  &.is-danger {
    border-color: #f5c6c6;
    color: #cf2a2a;
    background: #fff8f8;
  }

  &.is-primary {
    border-color: #2a7aff;
    color: #ffffff;
    background: #2a7aff;
  }
}
</style>
