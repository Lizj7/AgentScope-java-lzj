<template>
  <van-popup
    v-model:show="visible"
    position="bottom"
    round
    teleport="body"
    :style="{ height: '86vh' }"
  >
    <div v-if="activeTask" class="workbench-drawer">
      <!-- 1. 固定顶栏：标题、状态、耗时、停止/取消、关闭 -->
      <header class="wb-header">
        <div class="wb-header-top">
          <div class="wb-header-left">
            <strong class="wb-title">任务工作台</strong>
            <span class="wb-status-pill" :class="`is-${activeTask.status}`">
              <van-loading
                v-if="activeTask.status === 'running'"
                size="14px"
                color="#1d6fe2"
              />
              <span>{{ activeStatusLabel }}</span>
            </span>
            <span v-if="elapsedText" class="wb-elapsed">{{ elapsedText }}</span>
          </div>
          <div class="wb-header-right">
            <button
              v-if="canCancelActive"
              type="button"
              class="wb-cancel-btn"
              @click="$emit('cancel-task', activeTask)"
            >
              {{ activeTask.status === 'queued' ? '取消排队' : '停止' }}
            </button>
            <van-icon name="cross" class="wb-close-icon" @click="visible = false" />
          </div>
        </div>

        <!-- 并发多子任务横向切换栏 -->
        <div v-if="allTasks.length > 0" class="wb-task-switcher">
          <button
            v-for="(item, idx) in allTasks"
            :key="item.id"
            type="button"
            class="wb-task-chip"
            :class="[`is-${item.status}`, { active: item.id === activeTask.id }]"
            @click="$emit('select-task', item)"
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

      <!-- 2. 抽屉内三 Tab：执行进度 / 工作区产物 / 排查名单 -->
      <van-tabs v-model:active="innerTab" class="wb-tabs">
        <van-tab name="progress" title="执行进度" />
        <van-tab
          name="files"
          :title="workspaceFilesCount > 0 ? `工作区产物 (${workspaceFilesCount})` : '工作区产物'"
        />
        <van-tab
          name="screening"
          :title="currentScreeningUid ? '排查名单' : '排查名单'"
          :disabled="!currentScreeningUid"
        />
      </van-tabs>

      <!-- 3. 主体滚动区 -->
      <div class="wb-body">
        <!-- Tab 1：执行进度 -->
        <div v-show="innerTab === 'progress'" class="wb-progress-pane">
          <div v-if="activeTask.status === 'queued'" class="wb-notice is-warn">
            任务排队等待执行{{ currentQueuePos > 0 ? `（当前第 ${currentQueuePos} 位）` : '' }}，空出并发槽位后将自动启动。
          </div>
          <div v-else-if="activeTask.status === 'cancelled'" class="wb-notice">
            该子任务已取消。
          </div>

          <!-- 待人工确认引导条 -->
          <div
            v-if="activeTask.pendingInteraction"
            class="wb-review-tip"
            @click="$emit('review-task', activeTask)"
          >
            <span>当前阶段等待人工确认，点击前往审核</span>
            <van-icon name="arrow" />
          </div>

          <TaskProgressInfo
            :task="activeTask"
            :stageNameMap="stageNameMap"
            :analyzingTipIndex="analyzingTipIndex"
            :sticky="false"
          />

          <TaskStepInfo
            :task="activeTask"
            :stageNameMap="stageNameMap"
            @viewScreening="innerTab = 'screening'"
          />

          <ThoughtProcess
            :task="activeTask"
            :messageId="activeTask.id"
            :expanded="!!expandedThoughts[activeTask.id]"
            @toggle="onToggleThoughts"
          />

          <div v-if="activeTask.status === 'failed'" class="wb-retry-wrap">
            <button
              type="button"
              class="wb-retry-btn"
              @click="$emit('retry-task', activeTask)"
            >
              重试该子任务
            </button>
          </div>
        </div>

        <!-- Tab 2：工作区产物（Base64 预览） -->
        <div v-show="innerTab === 'files'" class="wb-pane">
          <WorkspaceFilesPanel
            :conversationId="conversationId"
            :task="activeTask"
            :allTasks="allTasks"
            :workspaceFiles="workspaceFiles"
          />
        </div>

        <!-- Tab 3：排查名单（严格绑定当前选中子任务的 uid） -->
        <div v-show="innerTab === 'screening'" class="wb-pane">
          <CheckList :uid="currentScreeningUid" />
        </div>
      </div>
    </div>
  </van-popup>
</template>

<script setup>
import { computed } from 'vue';
import TaskProgressInfo from '../task/TaskProgressInfo.vue';
import TaskStepInfo from '../task/TaskStepInfo.vue';
import ThoughtProcess from '../thought/ThoughtProcess.vue';
import WorkspaceFilesPanel from '../workspace/WorkspaceFilesPanel.vue';
import CheckList from '../checkResult/checkList.vue';
import { useWorkbenchTaskView } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkbenchTaskView';

const props = defineProps({
  show: { type: Boolean, default: false },
  initialTab: { type: String, default: 'progress' },
  conversationId: { type: String, default: '' },
  activeTask: { type: Object, default: null },
  allTasks: { type: Array, default: () => [] },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  stageNameMap: { type: Object, default: () => ({}) },
  analyzingTipIndex: { type: Number, default: 0 },
});

const emit = defineEmits([
  'update:show',
  'select-task',
  'cancel-task',
  'retry-task',
  'review-task',
]);

const visible = computed({
  get: () => props.show,
  set: (val) => emit('update:show', val),
});

const {
  innerTab,
  expandedThoughts,
  currentQueuePos,
  activeStatusLabel,
  elapsedText,
  canCancelActive,
  currentScreeningUid,
  workspaceFilesCount,
  onToggleThoughts,
} = useWorkbenchTaskView(props);
</script>

<style scoped lang="scss">
.workbench-drawer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f6f8fc;
}

.wb-header {
  flex-shrink: 0;
  padding: 22px 24px 16px;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;
}

.wb-header-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.wb-header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  flex-wrap: wrap;
}

.wb-title {
  font-size: 30px;
  font-weight: 600;
  color: #1f2d3d;
}

.wb-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 22px;
  font-weight: 600;
  padding: 4px 14px;
  border-radius: 999px;

  &.is-running {
    background: #e8f3ff;
    color: #1d6fe2;
  }
  &.is-queued {
    background: #fff7e6;
    color: #d46b08;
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
  &.is-stopped {
    background: #f2f4f7;
    color: #6b778c;
  }
}

.wb-elapsed {
  font-size: 22px;
  color: #7c8ea6;
}

.wb-header-right {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-shrink: 0;
}

.wb-cancel-btn {
  padding: 6px 16px;
  border-radius: 10px;
  border: 1px solid #f5c6c6;
  background: #fff8f8;
  color: #cf2a2a;
  font-size: 22px;
}

.wb-close-icon {
  font-size: 36px;
  color: #6b778c;
}

.wb-task-switcher {
  margin-top: 16px;
  display: flex;
  gap: 12px;
  overflow-x: auto;
  padding-bottom: 4px;

  &::-webkit-scrollbar {
    display: none;
  }
}

.wb-task-chip {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 340px;
  padding: 10px 16px;
  border-radius: 999px;
  border: 1px solid #dce5f2;
  background: #f7faff;
  color: #38506b;
  font-size: 23px;

  &.active {
    background: #e8f2ff;
    border-color: #2a7aff;
    color: #1d6fe2;
    font-weight: 600;
  }

  .wb-dot {
    width: 12px;
    height: 12px;
    border-radius: 50%;
    flex-shrink: 0;
    background: #9aa8bc;

    &.dot-running {
      background: #2a7aff;
    }
    &.dot-queued {
      background: #fa8c16;
    }
    &.dot-waiting_human {
      background: #cf5614;
    }
    &.dot-succeeded,
    &.dot-completed,
    &.dot-success {
      background: #52c41a;
    }
    &.dot-failed,
    &.dot-interrupted {
      background: #ff4d4f;
    }
  }

  .wb-chip-text {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .wb-chip-pos {
    font-size: 20px;
    color: #d46b08;
    font-weight: 600;
  }
}

.wb-tabs {
  flex-shrink: 0;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;
}

.wb-body {
  flex: 1;
  overflow-y: auto;
}

.wb-progress-pane {
  padding: 20px 24px 40px;
}

.wb-pane {
  min-height: 100%;
}

.wb-notice {
  margin-bottom: 18px;
  padding: 16px 20px;
  border-radius: 12px;
  background: #f2f4f7;
  color: #5b6d85;
  font-size: 24px;
  line-height: 34px;

  &.is-warn {
    background: #fff7e6;
    color: #ad5700;
    border: 1px solid #ffd591;
  }
}

.wb-review-tip {
  margin-bottom: 18px;
  padding: 16px 20px;
  border-radius: 12px;
  background: linear-gradient(90deg, #fff5eb 0%, #ffecd9 100%);
  border: 1px solid #ffd8b5;
  color: #b54708;
  font-size: 25px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.wb-retry-wrap {
  margin-top: 24px;
  display: flex;
  justify-content: center;

  .wb-retry-btn {
    padding: 14px 40px;
    border-radius: 12px;
    border: none;
    background: #2a7aff;
    color: #ffffff;
    font-size: 26px;
    font-weight: 600;
  }
}
</style>
