<template>
  <section
    class="subtask-card"
    :class="[`status-${task.status}`, { 'is-active': active }]"
    @click="$emit('select', task)"
  >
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
      <span class="inspect-link" @click.stop="$emit('select', task)">
        <span>工作台</span>
        <van-icon name="arrow" class="inspect-arrow" />
      </span>
    </div>

    <div class="card-title">{{ task.title || '子智能体分析任务' }}</div>

    <div class="card-sub">
      <template v-if="task.status === 'queued'">
        <span class="sub-warn">
          并发槽位已满，已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，空出后自动启动
        </span>
      </template>
      <template v-else-if="task.status === 'cancelled'">
        <span class="sub-muted">该子任务已取消</span>
      </template>
      <template v-else>
        <span v-if="currentStageText" class="sub-stage">当前：{{ currentStageText }}</span>
        <span v-if="stageCount > 0" class="sub-count">已产出 {{ stageCount }} 阶段</span>
        <span v-if="task.status === 'succeeded'" class="sub-done">· 点击查看报告与产物</span>
      </template>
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
</template>

<script setup>
import { computed } from 'vue';
import { latestStageResults, stageLabel, workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import { useTaskDisplay } from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskDisplay';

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

const { statusText } = useTaskDisplay();

const displayStatusText = computed(() => {
  if (props.task?.status === 'queued' && props.queuePosition > 0) {
    return `排队第 ${props.queuePosition} 位`;
  }
  return statusText(props.task?.status);
});

const canCancel = computed(() =>
  ['queued', 'running', 'waiting_human'].includes(props.task?.status)
);

const stageCount = computed(
  () => latestStageResults(props.task?.stageResults ?? []).length
);

const currentStageText = computed(() => {
  const code = props.task?.currentStage;
  if (!code) return '';
  return (
    props.task?.stageResults?.find((item) => item.stageCode === code)?.stageName ||
    props.stageNameMap[code] ||
    stageLabel(code)
  );
});

const errorText = computed(() =>
  props.task?.lastRunError ? workflowErrorText(props.task.lastRunError) : ''
);
</script>

<style scoped lang="scss">
.subtask-card {
  width: 100%;
  box-sizing: border-box;
  background: rgba(255, 255, 255, 0.92);
  border: 2px solid #e2ecfb;
  border-radius: 18px;
  padding: 20px 22px;
  box-shadow: 0 4px 14px rgba(59, 126, 255, 0.08);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;

  &.is-active {
    border-color: #3b7eff;
    box-shadow: 0 4px 16px rgba(59, 126, 255, 0.16);
  }
}

.card-top {
  display: flex;
  align-items: center;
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
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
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
  margin-bottom: 8px;
}

.card-sub {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 23px;
  line-height: 32px;
  color: #6b7c93;

  .sub-stage {
    color: #38506b;
    font-weight: 500;
  }
  .sub-count {
    color: #7c8ea6;
  }
  .sub-done {
    color: #1a8a4b;
  }
  .sub-warn {
    color: #ad5700;
  }
  .sub-muted {
    color: #8c99ab;
  }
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
