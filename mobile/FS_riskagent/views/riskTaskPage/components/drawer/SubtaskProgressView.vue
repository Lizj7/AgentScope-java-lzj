<template>
  <van-popup
    v-model:show="visible"
    position="right"
    teleport="body"
    :z-index="2100"
    :style="{ width: '100%', height: '100%' }"
  >
    <div v-if="activeTask" class="progress-page">
      <!-- 1. 顶部导航栏：< 具体子任务标题 | 状态/已用时 mm:ss -->
      <div class="progress-header">
        <FSHeaderTagBar
          :titleText="activeTask.title || '子任务执行进度'"
          :leftIcon="true"
          :leftBackCallBack="true"
          titleAlign="left"
          flexibleRight
          @leftIconCallBack="$emit('close')"
        >
          <template #right>
            <div class="header-status-meta" :class="`is-${activeTask.status}`">
              <van-loading
                v-if="isActiveRunning"
                size="13px"
                color="#1d6fe2"
                class="header-status-loading"
              />
              <span>{{ headerRightText }}</span>
            </div>
          </template>
        </FSHeaderTagBar>
      </div>

      <!-- 2. 主体滚动区：状态提示 + 异步进度卡片 + 阶段卡片列表 + 默认折叠的思考过程 -->
      <div class="progress-body">
        <div v-if="activeTask.status === 'queued'" class="status-notice is-warn">
          任务排队等待执行{{ currentQueuePos > 0 ? `（当前第 ${currentQueuePos} 位）` : '' }}，空出并发槽位后将自动启动。
        </div>
        <div v-else-if="isTerminated" class="status-notice">
          该子任务已终止。
        </div>
        <div v-if="errorText" class="status-notice is-error">
          {{ errorText }}
        </div>

        <!-- 后台异步作业实时进度区块（waiting_async_job） -->
        <div v-if="isWaitingAsyncJob" class="async-progress-card">
          <div class="async-progress-top">
            <span class="async-progress-title">
              <van-loading size="14px" color="#1d6fe2" />
              <span>{{ asyncJobProgress?.stageText || `${asyncJobLabel}，正在等待后台服务返回…` }}</span>
            </span>
            <span v-if="asyncJobProgress?.hasCount" class="async-progress-count">
              {{ asyncJobProgress.countText }} ({{ asyncJobProgress.percent }}%)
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

        <!-- 待人工确认引导条 -->
        <div
          v-if="activeTask.status === 'waiting_human' && activeTask.pendingInteraction"
          class="review-banner"
          @click="$emit('review-task', activeTask)"
        >
          <span>当前阶段等待人工确认，点击前往审核</span>
          <van-icon name="arrow" />
        </div>

        <!-- 阶段卡片列表外框 -->
        <div class="stages-frame">
          <div v-if="!stageList.length" class="stages-empty">
            <van-loading
              v-if="isActiveRunning"
              size="18px"
              color="#1d6fe2"
            />
            <span>
              {{
                isWaitingAsyncJob
                  ? asyncJobProgress?.stageText || '正在等待后台排查服务返回结果…'
                  : activeTask.status === 'running'
                    ? '正在初始化子智能体并准备首阶段分析…'
                    : '暂无阶段进展记录'
              }}
            </span>
          </div>

          <div v-else class="stages-card-list">
            <article
              v-for="stage in stageList"
              :key="stage.code"
              class="stage-card"
              :class="`stage-${stage.status}`"
            >
              <header class="stage-card-header">
                <div class="stage-card-title">
                  <span class="stage-dot" :class="`dot-${stage.status}`" />
                  <span class="stage-name">{{ stage.name }}</span>
                </div>
                <div class="stage-card-meta">
                  <span v-if="stage.fullTime" class="stage-time">{{ stage.fullTime }}</span>
                  <span class="stage-status" :class="`is-${stage.status}`">
                    {{ stageStatusText(stage.status) }}
                  </span>
                </div>
              </header>

              <div v-if="stage.summary" class="stage-card-body">
                <MarkdownContent :content="stage.summary" class="stage-md" />
              </div>
              <p v-else-if="stage.status === 'waiting_async_job'" class="stage-card-placeholder">
                {{ asyncJobProgress?.stageText || '正在等待后台服务完成…' }}
              </p>
              <p v-else-if="stage.status === 'running'" class="stage-card-placeholder">
                正在执行本阶段分析…
              </p>
              <p v-else-if="stage.status === 'waiting_human'" class="stage-card-placeholder">
                等待人工确认排查范围后继续执行
              </p>
            </article>
          </div>
        </div>

        <!-- 统一规范：模型思考过程（默认收起，切换任务或重进页面自动重置，运行中绝不自动展开） -->
        <ThoughtProcess
          v-if="visible"
          :task="activeTask"
          :messageId="activeTask.id || 'default'"
          :expanded="thoughtExpanded"
          :autoExpandRunning="false"
          @toggle="thoughtExpanded = !thoughtExpanded"
        />
      </div>

      <!-- 3. 底部辅助操作区：停止任务 / 本任务产物 / 排查名单 / 失败重试 -->
      <footer v-if="showFooterActions" class="progress-footer">
        <button
          v-if="canCancelActive"
          type="button"
          class="footer-btn is-danger"
          @click="$emit('cancel-task', activeTask)"
        >
          {{ activeTask.status === 'queued' ? '取消排队' : '停止任务' }}
        </button>
        <button
          v-if="taskFilesCount > 0"
          type="button"
          class="footer-btn is-secondary"
          @click="$emit('open-artifacts', activeTask)"
        >
          本任务产物 ({{ taskFilesCount }})
        </button>
        <button
          v-if="showScreeningEntry"
          type="button"
          class="footer-btn is-primary"
          @click="screeningVisible = true"
        >
          查看排查名单
        </button>
        <button
          v-if="activeTask.status === 'failed'"
          type="button"
          class="footer-btn is-primary"
          @click="$emit('retry-task', activeTask)"
        >
          重试分析任务
        </button>
      </footer>
    </div>
  </van-popup>

  <!-- 排查名单全屏弹层（仅在任务完成且存在排查名单 uid 时通过底部按钮触发） -->
  <van-popup
    v-model:show="screeningVisible"
    position="right"
    teleport="body"
    :z-index="2200"
    :style="{ width: '100%', height: '100%' }"
  >
    <div class="screening-page">
      <div class="progress-header">
        <FSHeaderTagBar
          titleText="排查名单"
          :leftIcon="true"
          :leftBackCallBack="true"
          titleAlign="left"
          flexibleRight
          @leftIconCallBack="screeningVisible = false"
        />
      </div>
      <div class="screening-body">
        <CheckList v-if="screeningVisible && currentScreeningUid" :uid="currentScreeningUid" />
      </div>
    </div>
  </van-popup>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import FSHeaderTagBar from '@/pages/FS_riskagent/component/FSHeaderTagBar/index.vue';
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import ThoughtProcess from '../thought/ThoughtProcess.vue';
import CheckList from '../checkResult/checkList.vue';
import { workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import {
  ACTIVE_TASK_STATUSES,
  TERMINATED_TASK_STATUSES,
  WAITING_ASYNC_JOB_STATUS,
  getAsyncJobStatusLabel,
  parseAsyncJobProgress,
} from '@/pages/FS_riskagent/utils/asyncJobUtils';
import {
  buildTaskStages,
  getTaskScreeningUid,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useMobileElapsedTimer } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useMobileElapsedTimer';

const props = defineProps({
  show: { type: Boolean, default: false },
  activeTask: { type: Object, default: null },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  activeAsyncJob: { type: Object, default: null },
  stageNameMap: { type: Object, default: () => ({}) },
});

const emit = defineEmits([
  'update:show',
  'close',
  'cancel-task',
  'retry-task',
  'review-task',
  'open-artifacts',
]);

const visible = computed({
  get: () => props.show,
  set: (val) => emit('update:show', val),
});

const screeningVisible = ref(false);
// 模型思考过程默认收起
const thoughtExpanded = ref(false);

const { statusText, isAnalysisCompleted } = useTaskDisplay();
const { clockElapsed } = useMobileElapsedTimer(() => props.activeTask);

const stageList = computed(() =>
  buildTaskStages(props.activeTask, props.stageNameMap)
);

const isWaitingAsyncJob = computed(
  () => props.activeTask?.status === WAITING_ASYNC_JOB_STATUS
);

const isActiveRunning = computed(() =>
  ['running', WAITING_ASYNC_JOB_STATUS].includes(props.activeTask?.status)
);

const isTerminated = computed(() =>
  TERMINATED_TASK_STATUSES.includes(props.activeTask?.status)
);

const canCancelActive = computed(() =>
  ACTIVE_TASK_STATUSES.includes(props.activeTask?.status)
);

const effectiveAsyncJob = computed(() => {
  if (!isWaitingAsyncJob.value) {
    return null;
  }
  return (
    props.activeAsyncJob ||
    props.taskMetaMap?.[props.activeTask?.id]?.activeAsyncJob ||
    props.activeTask?.active_async_job ||
    null
  );
});

const asyncJobLabel = computed(() => getAsyncJobStatusLabel(effectiveAsyncJob.value));

const asyncJobProgress = computed(() => parseAsyncJobProgress(effectiveAsyncJob.value));

const currentQueuePos = computed(
  () => props.taskMetaMap?.[props.activeTask?.id]?.queuePosition || 0
);

const errorText = computed(() =>
  props.activeTask?.lastRunError ? workflowErrorText(props.activeTask.lastRunError) : ''
);

const taskFilesCount = computed(() =>
  (props.workspaceFiles ?? []).filter((f) => f.sessionId === props.activeTask?.id).length
);

// 顶栏右侧状态 + 耗时文案（如：名单排查中/已用时 01:24）
const headerRightText = computed(() => {
  const status = props.activeTask?.status;
  if (!status) return '';
  if (status === 'queued') {
    return currentQueuePos.value > 0 ? `排队第${currentQueuePos.value}位` : '排队中';
  }
  let label = statusText(status);
  if (isWaitingAsyncJob.value) {
    label = asyncJobLabel.value;
  } else if (TERMINATED_TASK_STATUSES.includes(status)) {
    label = '已终止';
  }
  if (!clockElapsed.value) {
    return label;
  }
  const timePrefix = ['running', WAITING_ASYNC_JOB_STATUS, 'waiting_human'].includes(status)
    ? '已用时'
    : '用时';
  return `${label}/${timePrefix} ${clockElapsed.value}`;
});

const currentScreeningUid = computed(() => getTaskScreeningUid(props.activeTask));

const showScreeningEntry = computed(
  () => Boolean(currentScreeningUid.value) && isAnalysisCompleted(props.activeTask)
);

const showFooterActions = computed(
  () =>
    canCancelActive.value ||
    taskFilesCount.value > 0 ||
    showScreeningEntry.value ||
    props.activeTask?.status === 'failed'
);

function stageStatusText(status) {
  if (status === WAITING_ASYNC_JOB_STATUS) {
    return asyncJobLabel.value;
  }
  if (TERMINATED_TASK_STATUSES.includes(status)) {
    return '已终止';
  }
  return statusText(status);
}

watch(
  () => [props.show, props.activeTask?.id],
  () => {
    screeningVisible.value = false;
    thoughtExpanded.value = false;
  }
);
</script>

<style scoped lang="scss">
.progress-page,
.screening-page {
  height: 100%;
  width: 100%;
  display: flex;
  flex-direction: column;
  background: #f5f8fc;
  overflow: hidden;
  user-select: none;
  -webkit-user-select: none;
}

.progress-header {
  flex-shrink: 0;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;
}

.header-status-meta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 22px;
  font-weight: 500;
  color: #5b6d85;
  white-space: nowrap;

  .header-status-loading {
    display: inline-flex;
  }

  &.is-running,
  &.is-waiting_async_job {
    color: #1d6fe2;
  }
  &.is-succeeded,
  &.is-completed,
  &.is-success {
    color: #1a8a4b;
  }
  &.is-waiting_human {
    color: #cf5614;
  }
  &.is-failed,
  &.is-interrupted {
    color: #cf2a2a;
  }
}

.progress-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 24px 32px;
}

.status-notice {
  margin-bottom: 18px;
  padding: 16px 20px;
  border-radius: 12px;
  background: #eef2f7;
  color: #5b6d85;
  font-size: 24px;
  line-height: 34px;

  &.is-warn {
    background: #fff7e6;
    color: #ad5700;
    border: 1px solid #ffd591;
  }

  &.is-error {
    background: #fff2f2;
    color: #cf2a2a;
    border: 1px solid #ffd6d6;
  }
}

.async-progress-card {
  margin-bottom: 18px;
  padding: 18px 20px;
  border-radius: 14px;
  background: #f3f8ff;
  border: 1px solid #cfe2ff;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.async-progress-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.async-progress-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  font-size: 23px;
  color: #244b7d;

  span {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.async-progress-count {
  flex-shrink: 0;
  font-size: 22px;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

.async-progress-bar {
  position: relative;
  height: 10px;
  border-radius: 999px;
  background: #dcebff;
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
    animation: asyncCardSlide 1.8s ease-in-out infinite;
  }
}

.async-progress-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

@keyframes asyncCardSlide {
  0% { left: -38%; }
  100% { left: 100%; }
}

.review-banner {
  margin-bottom: 18px;
  padding: 16px 20px;
  border-radius: 12px;
  background: linear-gradient(90deg, #fff5eb 0%, #ffecd9 100%);
  border: 1px solid #ffd8b5;
  color: #b54708;
  font-size: 24px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

/* 阶段卡片外框容器 */
.stages-frame {
  padding: 20px;
  border-radius: 18px;
  background: #ffffff;
  border: 1px solid #e1eaf6;
  box-shadow: 0 2px 12px rgba(31, 45, 61, 0.04);
}

.stages-empty {
  padding: 72px 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  font-size: 24px;
  color: #8494a7;
  text-align: center;
}

.stages-card-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

/* 单阶段独立卡片 */
.stage-card {
  padding: 20px 22px;
  border-radius: 14px;
  background: #ffffff;
  border: 1px solid #e6edf7;
  box-shadow: 0 2px 8px rgba(31, 45, 61, 0.03);

  &.stage-running,
  &.stage-waiting_async_job {
    background: linear-gradient(180deg, #f3f8ff 0%, #f9fbff 100%);
    border-color: #b7d3fc;
  }

  &.stage-waiting_human {
    background: #fffaf5;
    border-color: #ffd8b5;
  }

  &.stage-failed,
  &.stage-interrupted {
    background: #fff8f8;
    border-color: #f6c8c8;
  }
}

.stage-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.stage-card-title {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.stage-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-succeeded,
  &.dot-completed,
  &.dot-success {
    background: #1ea85a;
  }

  &.dot-running,
  &.dot-waiting_async_job {
    background: #1d6fe2;
    box-shadow: 0 0 0 4px rgba(29, 111, 226, 0.22);
    animation: stageDotPulse 1.4s ease-in-out infinite;
  }

  &.dot-waiting_human {
    background: #ef6c00;
  }

  &.dot-failed,
  &.dot-interrupted {
    background: #df3232;
  }
}

@keyframes stageDotPulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

.stage-name {
  font-family: PingFangSC-Semibold;
  font-size: 26px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 34px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stage-card-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
  white-space: nowrap;
}

.stage-time {
  font-size: 20px;
  color: #93a3b8;
}

.stage-status {
  font-size: 22px;
  font-weight: 500;
  color: #6b778c;

  &.is-succeeded,
  &.is-completed,
  &.is-success {
    color: #1a8a4b;
  }
  &.is-running,
  &.is-waiting_async_job {
    color: #1d6fe2;
    font-weight: 600;
  }
  &.is-waiting_human {
    color: #cf5614;
  }
  &.is-failed,
  &.is-interrupted {
    color: #cf2a2a;
  }
}

.stage-card-body {
  font-size: 24px;
  color: #3d4f66;
  line-height: 36px;
  word-break: break-word;

  .stage-md {
    :deep(.markdown-content) {
      background: transparent !important;
      padding: 0 !important;
      font-size: 24px;
      color: #3d4f66;
      line-height: 36px;

      p {
        margin: 4px 0;
      }
    }
  }
}

.stage-card-placeholder {
  margin: 0;
  font-size: 23px;
  color: #8494a7;
  line-height: 34px;
}

.progress-footer {
  flex-shrink: 0;
  padding: 18px 24px 28px;
  background: #ffffff;
  border-top: 1px solid #ebeff5;
  display: flex;
  gap: 14px;
}

.footer-btn {
  flex: 1;
  height: 78px;
  border-radius: 14px;
  border: 1px solid transparent;
  font-size: 25px;
  font-weight: 600;

  &.is-primary {
    background: #2a7aff;
    color: #ffffff;
  }

  &.is-secondary {
    background: #f0f6ff;
    border-color: #c7daf8;
    color: #1d6fe2;
  }

  &.is-danger {
    background: #fff3f3;
    border-color: #f5c6c6;
    color: #cf2a2a;
  }
}

.screening-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 20px 32px;
}
</style>
