<template>
  <van-popup
    v-model:show="visible"
    position="right"
    teleport="body"
    :z-index="2000"
    :style="{ width: '100%', height: '100%' }"
  >
    <div class="overview-page">
      <!-- 1. 顶部导航栏：< 进度概览 -->
      <div class="overview-header">
        <FSHeaderTagBar
          titleText="进度概览"
          :leftIcon="true"
          :leftBackCallBack="true"
          titleAlign="left"
          flexibleRight
          @leftIconCallBack="visible = false"
        />
      </div>

      <!-- 2. 上半区：子任务执行概览列表 -->
      <div class="overview-task-list">
        <div v-if="!allTasks.length" class="overview-empty">
          当前会话暂无分析子任务
        </div>

        <div
          v-for="(item, idx) in allTasks"
          :key="item.id"
          class="task-row"
          :class="[`is-${item.status}`, { 'is-selected': activeTask?.id === item.id }]"
          @click="handleRowSelect(item)"
        >
          <div class="task-row-left">
            <span class="task-dot" :class="`dot-${item.status}`" />
            <span class="task-title">{{ item.title || `子任务 ${idx + 1}` }}</span>
          </div>

          <div class="task-row-right" @click.stop>
            <!-- 分析中：执行阶段X/4 + 终止 -->
            <template v-if="item.status === 'running'">
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('open-progress', item)"
              >
                执行阶段{{ stageProgressText(item) }}
              </button>
              <button
                type="button"
                class="row-action is-danger"
                @click="$emit('cancel-task', item)"
              >
                终止
              </button>
            </template>

            <!-- 已完成：执行查看 + 工作产物 -->
            <template v-else-if="isCompleted(item)">
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('open-progress', item)"
              >
                执行查看
              </button>
              <button
                type="button"
                class="row-action is-artifact"
                :class="{ 'is-active': activeTask?.id === item.id }"
                @click="handleFocusArtifacts(item)"
              >
                工作产物
              </button>
            </template>

            <!-- 待人工确认：执行阶段X/4 + 去审核 -->
            <template v-else-if="item.status === 'waiting_human'">
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('open-progress', item)"
              >
                执行阶段{{ stageProgressText(item) }}
              </button>
              <button
                type="button"
                class="row-action is-warn"
                @click="$emit('review-task', item)"
              >
                去审核
              </button>
            </template>

            <!-- 排队中：排队第N位 + 取消 -->
            <template v-else-if="item.status === 'queued'">
              <span class="row-status is-queued">
                {{ queueLabel(item) }}
              </span>
              <button
                type="button"
                class="row-action is-danger"
                @click="$emit('cancel-task', item)"
              >
                取消
              </button>
            </template>

            <!-- 执行失败：执行查看 + 重试 -->
            <template v-else-if="item.status === 'failed'">
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('open-progress', item)"
              >
                执行查看
              </button>
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('retry-task', item)"
              >
                重试
              </button>
            </template>

            <!-- 已终止 / 已取消：执行查看 + 已终止 -->
            <template v-else>
              <button
                type="button"
                class="row-action is-link"
                @click="$emit('open-progress', item)"
              >
                执行查看
              </button>
              <span class="row-status is-muted">已终止</span>
            </template>
          </div>
        </div>
      </div>

      <!-- 3. 下半区：工作区产物面板 -->
      <div class="overview-files-card" :class="{ 'is-highlighted': filesHighlighted }">
        <WorkspaceFilesPanel
          :conversationId="conversationId"
          :task="activeTask"
          :allTasks="allTasks"
          :workspaceFiles="workspaceFiles"
          :initialScope="panelInitialScope"
          :scopeTick="panelScopeTick"
        />
      </div>
    </div>
  </van-popup>
</template>

<script setup>
import { computed, onUnmounted, ref, watch } from 'vue';
import FSHeaderTagBar from '@/pages/FS_riskagent/component/FSHeaderTagBar/index.vue';
import WorkspaceFilesPanel from '../workspace/WorkspaceFilesPanel.vue';
import { getTaskStageProgress } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';

const SUCCESS_STATUSES = ['succeeded', 'completed', 'success'];

const props = defineProps({
  show: { type: Boolean, default: false },
  conversationId: { type: String, default: '' },
  activeTask: { type: Object, default: null },
  allTasks: { type: Array, default: () => [] },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  stageNameMap: { type: Object, default: () => ({}) },
  initialScope: { type: String, default: 'current' },
  scopeTick: { type: Number, default: 0 },
});

const emit = defineEmits([
  'update:show',
  'select-task',
  'open-progress',
  'cancel-task',
  'retry-task',
  'review-task',
]);

const visible = computed({
  get: () => props.show,
  set: (val) => emit('update:show', val),
});

// 局部触发工作区产物切回「当前任务」及短暂高亮反馈
const localScopeTick = ref(0);
const panelInitialScope = ref(props.initialScope || 'current');
const filesHighlighted = ref(false);
let highlightTimer = null;

watch(
  () => props.scopeTick,
  () => {
    panelInitialScope.value = props.initialScope || 'current';
  }
);

const panelScopeTick = computed(() => props.scopeTick + localScopeTick.value);

function triggerFilesHighlight() {
  if (highlightTimer) {
    window.clearTimeout(highlightTimer);
  }
  filesHighlighted.value = true;
  highlightTimer = window.setTimeout(() => {
    filesHighlighted.value = false;
    highlightTimer = null;
  }, 900);
}

function isCompleted(task) {
  return SUCCESS_STATUSES.includes(task?.status);
}

function stageProgressText(task) {
  return getTaskStageProgress(task, props.stageNameMap).text;
}

function queueLabel(task) {
  const pos = props.taskMetaMap?.[task?.id]?.queuePosition || 0;
  return pos > 0 ? `排队第${pos}位` : '排队中';
}

function handleRowSelect(task) {
  emit('select-task', task);
}

function handleFocusArtifacts(task) {
  emit('select-task', task);
  panelInitialScope.value = 'current';
  localScopeTick.value += 1;
  triggerFilesHighlight();
}

onUnmounted(() => {
  if (highlightTimer) {
    window.clearTimeout(highlightTimer);
    highlightTimer = null;
  }
});
</script>

<style scoped lang="scss">
.overview-page {
  height: 100%;
  width: 100%;
  display: flex;
  flex-direction: column;
  background: #f5f8fc;
  overflow: hidden;
  user-select: none;
  -webkit-user-select: none;
}

.overview-header {
  flex-shrink: 0;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;
}

.overview-task-list {
  flex: 2 1 0;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.overview-empty {
  padding: 80px 24px;
  text-align: center;
  font-size: 26px;
  color: #8c99ab;
}

.task-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 24px 22px;
  background: #ffffff;
  border: 2px solid #e8eff8;
  border-radius: 16px;
  box-shadow: 0 2px 10px rgba(31, 45, 61, 0.04);
  transition: border-color 0.2s ease, background-color 0.2s ease;

  &.is-selected {
    border-color: #9dc2fa;
    background: #f6faff;
  }
}

.task-row-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
}

.task-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bc;

  &.dot-running {
    background: #2a7aff;
    box-shadow: 0 0 0 4px rgba(42, 122, 255, 0.2);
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
    background: #1ea85a;
  }
  &.dot-failed,
  &.dot-interrupted {
    background: #df3232;
  }
}

.task-title {
  flex: 1;
  min-width: 0;
  font-family: PingFangSC-Medium;
  font-size: 27px;
  font-weight: 500;
  color: #1f2d3d;
  line-height: 36px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-row-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 16px;
}

.row-action {
  padding: 8px 14px;
  border-radius: 10px;
  border: none;
  background: transparent;
  font-size: 24px;
  font-weight: 500;
  line-height: 30px;
  white-space: nowrap;

  &.is-link {
    color: #1d6fe2;
    background: #f0f6ff;
  }

  &.is-artifact {
    color: #2c3e55;
    background: #f2f5fa;

    &.is-active {
      color: #1d6fe2;
      background: #e6f1ff;
      font-weight: 600;
    }
  }

  &.is-danger {
    color: #cf2a2a;
    background: #fff3f3;
  }

  &.is-warn {
    color: #cf5614;
    background: #fff3e6;
  }
}

.row-status {
  padding: 8px 12px;
  font-size: 24px;
  line-height: 30px;
  white-space: nowrap;

  &.is-muted {
    color: #8c99ab;
  }

  &.is-queued {
    color: #d46b08;
  }
}

.overview-files-card {
  flex: 1 1 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  margin: 0 20px 20px;
  border-radius: 20px;
  border: 2px solid #e2eaf6;
  background: #ffffff;
  box-shadow: 0 -2px 16px rgba(31, 45, 61, 0.06);
  overflow: hidden;
  transition: border-color 0.25s ease, box-shadow 0.25s ease;

  &.is-highlighted {
    border-color: #2a7aff;
    box-shadow: 0 0 0 4px rgba(42, 122, 255, 0.14);
  }
}
</style>
