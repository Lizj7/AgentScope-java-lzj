<script setup>
import ErrorNotice from '../common/ErrorNotice.vue'
import HumanReviewPanel from './HumanReviewPanel.vue'
import { stageLabel, workflowErrorText } from '@/utils/display'
import { Loading } from '@element-plus/icons-vue'
import { useAgentTaskCard } from '@/composables/sessions/useAgentTaskCard'

const props = defineProps({
  task: { type: Object, required: true },
  active: { type: Boolean, default: false },
  queuePosition: { type: Number, default: 0 },
  agentName: { type: String, default: '' },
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
  canCancel,
  stages,
  currentStageText,
  latestToolHint,
  handleReset,
  respond,
  handleCancel
} = useAgentTaskCard(props, emit)
</script>

<template>
  <section
    class="chat-task-compact"
    :class="[`status-${task.status}`, { 'is-active-card': active }]"
    aria-label="智能体分析任务"
    @click="emit('select')"
  >
    <div class="compact-top-row">
      <div class="compact-meta">
        <span class="task-state-pill" :class="`is-${task.status}`">
          <el-icon v-if="task.status === 'running'" class="is-loading" :size="12">
            <Loading />
          </el-icon>
          {{ statusText }}
        </span>
        <strong class="compact-title" :title="task.title || task.id">
          {{ task.title || '子智能体分析任务' }}
        </strong>
        <span v-if="agentName" class="compact-agent-tag">{{ agentName }}</span>
      </div>
      <div class="compact-actions" @click.stop>
        <button
          type="button"
          class="task-card-btn inspect-btn"
          :class="{ active }"
          @click="emit('select')"
        >
          {{ active ? '已在右侧展示' : '查看成果 →' }}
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

    <div class="compact-sub-row">
      <template v-if="task.status === 'queued'">
        <span class="compact-hint is-warn">
          并发槽位已满，已持久化排队{{ queuePosition > 0 ? `（第 ${queuePosition} 位）` : '' }}，空出后自动启动
        </span>
      </template>
      <template v-else-if="task.status === 'cancelled'">
        <span class="compact-hint">排队任务已取消</span>
      </template>
      <template v-else>
        <span v-if="currentStageText" class="compact-stage-text">
          当前阶段：{{ currentStageText }}
        </span>
        <span v-if="stages.length" class="compact-stage-count">
          已产出 {{ stages.length }} 个阶段
        </span>
        <span v-if="task.status === 'running' && latestToolHint" class="compact-tool-hint">
          · {{ latestToolHint }}
        </span>
        <span v-else-if="task.status === 'succeeded'" class="compact-done-hint">
          · 阶段摘要与工作区产物已在右侧就绪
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

    <section v-if="task.pendingInteraction" class="chat-review-stage" @click.stop>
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
</template>

<style scoped lang="scss">
.chat-task-compact {
  border: 1px solid #e5ecf6;
  border-radius: 10px;
  background: #ffffff;
  padding: 11px 14px;
  cursor: pointer;
  transition: border-color 0.18s, box-shadow 0.18s, background-color 0.18s;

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

.task-state-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  white-space: nowrap;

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

.compact-stage-text {
  color: #38506b;
  font-weight: 500;
}

.compact-stage-count {
  color: #7c8ea6;
}

.compact-tool-hint {
  color: #256bd6;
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
