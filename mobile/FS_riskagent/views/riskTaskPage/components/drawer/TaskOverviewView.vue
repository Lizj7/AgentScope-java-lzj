<template>
  <van-popup
    v-model:show="visible"
    position="right"
    teleport="body"
    :z-index="2000"
    :style="{ width: '100%', height: '100%' }"
  >
    <div class="overview-page">
      <!-- 1. 顶部导航栏：< 任务工作台（保持全屏独立页形态） -->
      <div class="overview-header">
        <FSHeaderTagBar
          titleText="任务工作台"
          :leftIcon="true"
          :leftBackCallBack="true"
          titleAlign="left"
          flexibleRight
          @leftIconCallBack="visible = false"
        />

        <!-- 顶部内嵌分段 Tab：任务看板 (N) | 工作区产物 (M) -->
        <div class="overview-seg-bar" role="tablist" aria-label="工作台视图切换">
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'board'"
            class="seg-tab"
            :class="{ active: activeTab === 'board' }"
            @click="activeTab = 'board'"
          >
            <span>任务看板</span>
            <span class="seg-count">{{ allTasks.length }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'files'"
            class="seg-tab"
            :class="{ active: activeTab === 'files' }"
            @click="activeTab = 'files'"
          >
            <span>工作区产物</span>
            <span class="seg-count">{{ workspaceFiles.length }}</span>
          </button>
        </div>
      </div>

      <!-- 2. Tab 一：完整单会话任务看板 -->
      <div v-if="activeTab === 'board'" class="board-pane">
        <!-- 4 态横向滑动筛选条（waitingHuman > 0 时动态插入「待确认」） -->
        <div class="board-filter-bar" role="tablist" aria-label="任务状态筛选">
          <button
            v-for="tab in filterTabs"
            :key="tab.key"
            type="button"
            role="tab"
            :aria-selected="boardFilter === tab.key"
            class="filter-pill"
            :class="[`is-${tab.key}`, { active: boardFilter === tab.key }]"
            @click="boardFilter = tab.key"
          >
            <span v-if="tab.alert" class="filter-alert-dot" aria-hidden="true" />
            <span>{{ tab.label }}</span>
            <span class="filter-count">{{ tab.count }}</span>
          </button>
        </div>

        <div class="board-list-scroll">
          <div v-if="!filteredTasks.length" class="overview-empty">
            {{ boardFilter === 'all' ? '当前会话暂无分析子任务' : '当前筛选条件下暂无任务' }}
          </div>

          <article
            v-for="item in filteredTasks"
            :key="item.id"
            class="board-card"
            :class="[`is-${item.status}`, { 'is-selected': activeTask?.id === item.id }]"
            @click="handleOpenDetail(item)"
          >
            <!-- 首行：状态胶囊 + 标题（最多 2 行）+ 紧凑耗时 -->
            <div class="bc-head">
              <span class="bc-status-pill" :class="`is-${item.status}`">
                <van-loading
                  v-if="isTaskActiveRunning(item)"
                  size="11px"
                  color="#1d6fe2"
                  class="bc-loading"
                />
                <span>{{ taskStatusLabel(item) }}</span>
              </span>
              <span class="bc-elapsed">{{ compactDuration(item) }}</span>
            </div>

            <div class="bc-title">{{ item.title || '子智能体分析任务' }}</div>

            <!-- 进度与状态说明行 -->
            <div class="bc-meta-line">
              <span v-if="agentNameOf(item)" class="bc-agent">{{ agentNameOf(item) }}</span>
              <span v-if="agentNameOf(item)" class="bc-sep">·</span>
              <span class="bc-progress-text">{{ taskProgressDesc(item) }}</span>
            </div>

            <!-- 异步排查进度条 -->
            <div v-if="isWaitingAsync(item)" class="bc-bar-wrap">
              <div
                class="bc-bar"
                :class="{ 'is-indeterminate': !asyncProgressOf(item)?.hasCount }"
              >
                <span
                  v-if="asyncProgressOf(item)?.hasCount"
                  class="bc-bar-fill"
                  :style="{ width: `${asyncProgressOf(item).percent}%` }"
                />
              </div>
              <span v-if="asyncProgressOf(item)?.hasCount" class="bc-bar-num">
                {{ asyncProgressOf(item).percent }}%
              </span>
            </div>

            <!-- 运行中轻量流光条 -->
            <div v-else-if="item.status === 'running'" class="bc-bar-wrap">
              <div class="bc-bar is-indeterminate" />
            </div>

            <!-- 失败摘要 -->
            <div v-else-if="item.status === 'failed' && errorSummaryOf(item)" class="bc-error-strip">
              {{ errorSummaryOf(item) }}
            </div>

            <!-- 产物快捷预览芯片（横向滑动） -->
            <div v-if="filesOfTask(item).length" class="bc-files-strip" @click.stop>
              <button
                v-for="file in filesOfTask(item)"
                :key="file.target"
                type="button"
                class="bc-file-chip"
                @click="openPreview(file)"
              >
                <span class="bc-file-badge" :class="fileBadge(file).cls">
                  {{ fileBadge(file).text }}
                </span>
                <span class="bc-file-name">{{ file.fileName }}</span>
              </button>
            </div>

            <!-- 操作栏（最多 2~3 个大热区按钮） -->
            <div class="bc-actions" @click.stop>
              <button
                v-if="canCancelTask(item)"
                type="button"
                class="bc-btn is-danger"
                @click="$emit('cancel-task', item)"
              >
                {{ item.status === 'queued' ? '取消排队' : '停止' }}
              </button>
              <button
                v-if="item.status === 'waiting_human'"
                type="button"
                class="bc-btn is-warn"
                @click="$emit('review-task', item)"
              >
                去审核
              </button>
              <button
                v-if="item.status === 'failed'"
                type="button"
                class="bc-btn is-primary"
                @click="$emit('retry-task', item)"
              >
                重试
              </button>
              <button
                v-if="isCompleted(item) && filesOfTask(item).length > 0"
                type="button"
                class="bc-btn"
                @click="handleOpenMail(item)"
              >
                发邮件
              </button>
              <button
                type="button"
                class="bc-btn is-detail"
                @click="handleOpenDetail(item)"
              >
                查看详情
              </button>
            </div>
          </article>
        </div>
      </div>

      <!-- 3. Tab 二：全量工作区产物面板 -->
      <div v-else class="overview-files-pane">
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

    <!-- 单任务快捷发邮件弹框 -->
    <SendMailDrawer
      v-model:show="mailDrawerVisible"
      :files="mailFiles"
      :conversationId="conversationId"
      :sessionId="mailTask?.id || ''"
    />
  </van-popup>
</template>

<script setup>
import { computed, ref, toRefs, watch } from 'vue';
import FSHeaderTagBar from '@/pages/FS_riskagent/component/FSHeaderTagBar/index.vue';
import WorkspaceFilesPanel from '../workspace/WorkspaceFilesPanel.vue';
import SendMailDrawer from '../workspace/SendMailDrawer.vue';
import { workflowErrorText } from '@/pages/FS_riskagent/utils/display';
import {
  ACTIVE_TASK_STATUSES,
  SUCCESS_TASK_STATUSES,
  TERMINATED_TASK_STATUSES,
  WAITING_ASYNC_JOB_STATUS,
  buildTaskBoardTabs,
  filterBoardTasks,
  getAsyncJobStatusLabel,
  parseAsyncJobProgress,
  sortBoardTasks,
} from '@/pages/FS_riskagent/utils/asyncJobUtils';
import {
  getTaskStageProgress,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useWorkspaceFiles } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkspaceFiles';
import { useWorkspaceFilePreview } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkspaceFilePreview';

const props = defineProps({
  show: { type: Boolean, default: false },
  conversationId: { type: String, default: '' },
  activeTask: { type: Object, default: null },
  allTasks: { type: Array, default: () => [] },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  stageNameMap: { type: Object, default: () => ({}) },
  initialScope: { type: String, default: 'current' },
  initialTab: { type: String, default: 'board' },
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

const { conversationId, activeTask } = toRefs(props);

const visible = computed({
  get: () => props.show,
  set: (val) => emit('update:show', val),
});

const activeTab = ref(props.initialTab || 'board');
const boardFilter = ref('all');
const panelInitialScope = ref(props.initialScope || 'current');
const panelScopeTick = computed(() => props.scopeTick);

const mailDrawerVisible = ref(false);
const mailTask = ref(null);
const mailFiles = ref([]);

const { statusText, formatDuration } = useTaskDisplay();
const { fileBadge } = useWorkspaceFiles(props);
const { openPreview } = useWorkspaceFilePreview(conversationId, activeTask);

watch(
  () => props.scopeTick,
  () => {
    panelInitialScope.value = props.initialScope || 'current';
    if (props.initialTab) {
      activeTab.value = props.initialTab;
    }
  }
);

const filterTabs = computed(() => buildTaskBoardTabs(props.allTasks));

// 若「待确认」动态 Tab 归零消失，自动回退到「全部」
watch(
  () => filterTabs.value.some((tab) => tab.key === 'waiting_human'),
  (hasWaiting) => {
    if (!hasWaiting && boardFilter.value === 'waiting_human') {
      boardFilter.value = 'all';
    }
  }
);

const filteredTasks = computed(() => {
  const list = filterBoardTasks(props.allTasks, boardFilter.value);
  return sortBoardTasks(list, 'priority');
});

function isCompleted(task) {
  return SUCCESS_TASK_STATUSES.includes(task?.status);
}

function isWaitingAsync(task) {
  return task?.status === WAITING_ASYNC_JOB_STATUS;
}

function isTaskActiveRunning(task) {
  return ['running', WAITING_ASYNC_JOB_STATUS].includes(task?.status);
}

function canCancelTask(task) {
  return ACTIVE_TASK_STATUSES.includes(task?.status);
}

function asyncJobOf(task) {
  return props.taskMetaMap?.[task?.id]?.activeAsyncJob || task?.active_async_job || null;
}

function asyncProgressOf(task) {
  if (!isWaitingAsync(task)) return null;
  return parseAsyncJobProgress(asyncJobOf(task));
}

function agentNameOf(task) {
  return props.taskMetaMap?.[task?.id]?.agentName || '';
}

function taskStatusLabel(task) {
  const status = task?.status;
  if (status === 'queued') {
    const pos = props.taskMetaMap?.[task?.id]?.queuePosition || 0;
    return pos > 0 ? `排队第${pos}位` : '排队中';
  }
  if (isWaitingAsync(task)) {
    return getAsyncJobStatusLabel(asyncJobOf(task));
  }
  if (TERMINATED_TASK_STATUSES.includes(status)) {
    return '已终止';
  }
  return statusText(status);
}

function taskProgressDesc(task) {
  const status = task?.status;
  if (isWaitingAsync(task)) {
    const progress = asyncProgressOf(task);
    if (progress?.stageText && progress?.countText) {
      return `${progress.stageText} · ${progress.countText}`;
    }
    return progress?.stageText || progress?.countText || '正在等待后台排查返回…';
  }
  if (status === 'running') {
    const sp = getTaskStageProgress(task, props.stageNameMap);
    return `阶段 ${sp.text} · 分析中`;
  }
  if (status === 'queued') {
    return '并发槽位释放后自动启动';
  }
  if (status === 'waiting_human') {
    return '等待人工确认排查范围';
  }
  if (isCompleted(task)) {
    const sp = getTaskStageProgress(task, props.stageNameMap);
    return `已完成 ${sp.current} 个阶段`;
  }
  if (status === 'failed') {
    return '执行异常中断';
  }
  return '任务已终止';
}

function errorSummaryOf(task) {
  return task?.lastRunError ? workflowErrorText(task.lastRunError) : '';
}

function compactDuration(task) {
  const text = formatDuration(task);
  return text === '--' ? '' : text;
}

function artifactPriority(file) {
  const name = (file?.fileName || '').toLowerCase();
  if (name.endsWith('.pdf')) return 0;
  if (name.endsWith('.xlsx') || name.endsWith('.xls')) return 1;
  if (name.endsWith('.md')) return 2;
  return 3;
}

function filesOfTask(task) {
  return (props.workspaceFiles ?? [])
    .filter((f) => f.sessionId === task?.id)
    .sort((a, b) => artifactPriority(a) - artifactPriority(b));
}

function handleOpenDetail(task) {
  emit('select-task', task);
  emit('open-progress', task);
}

function handleOpenMail(task) {
  mailTask.value = task;
  mailFiles.value = filesOfTask(task);
  mailDrawerVisible.value = true;
}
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
  border-bottom: 1px solid #e6edf7;
}

.overview-seg-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 24px 16px;
}

.seg-tab {
  flex: 1;
  height: 64px;
  border: 1px solid #e2eaf5;
  border-radius: 12px;
  background: #f5f8fc;
  color: #4f6480;
  font-size: 25px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;

  &.active {
    background: #eaf2ff;
    border-color: #2a7aff;
    color: #1d6fe2;
    font-weight: 600;
  }
}

.seg-count {
  min-width: 30px;
  height: 30px;
  padding: 0 9px;
  border-radius: 999px;
  background: rgba(29, 111, 226, 0.12);
  color: #1d6fe2;
  font-size: 20px;
  line-height: 30px;
  font-variant-numeric: tabular-nums;
}

.board-pane {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.board-filter-bar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 24px;
  overflow-x: auto;
  background: #ffffff;
  border-bottom: 1px solid #eef2f8;
  scrollbar-width: none;

  &::-webkit-scrollbar {
    display: none;
  }
}

.filter-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 18px;
  border-radius: 999px;
  border: 1px solid #dce5f2;
  background: #f8fbff;
  color: #4c6280;
  font-size: 23px;
  line-height: 30px;
  white-space: nowrap;

  &.active {
    background: #eaf2ff;
    border-color: #2a7aff;
    color: #1d6fe2;
    font-weight: 600;
  }

  &.is-waiting_human {
    border-color: #ffd8b5;
    background: #fff6ee;
    color: #c24e10;

    &.active {
      background: #ffebd9;
      border-color: #ef6c00;
    }
  }
}

.filter-alert-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #ef6c00;
}

.filter-count {
  font-size: 20px;
  opacity: 0.85;
  font-variant-numeric: tabular-nums;
}

.board-list-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 20px 32px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.overview-empty {
  padding: 100px 24px;
  text-align: center;
  font-size: 26px;
  color: #8c99ab;
}

.board-card {
  background: #ffffff;
  border: 1.5px solid #e6edf7;
  border-left: 6px solid #cbd7e8;
  border-radius: 16px;
  padding: 20px 22px;
  box-shadow: 0 2px 12px rgba(31, 45, 61, 0.04);
  display: flex;
  flex-direction: column;
  gap: 12px;

  &.is-selected {
    border-color: #3b7eff;
  }
  &.is-running,
  &.is-waiting_async_job {
    border-left-color: #2a7aff;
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

.bc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.bc-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 20px;
  font-weight: 600;
  white-space: nowrap;

  .bc-loading {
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

.bc-elapsed {
  font-size: 21px;
  color: #7c8da6;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.bc-title {
  font-family: PingFangSC-Semibold;
  font-size: 27px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 38px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  word-break: break-word;
}

.bc-meta-line {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 22px;
  color: #5b6d85;
  min-width: 0;
}

.bc-agent {
  flex-shrink: 0;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #3a5270;
  font-weight: 500;
}

.bc-sep {
  color: #c2cddc;
}

.bc-progress-text {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bc-bar-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.bc-bar {
  position: relative;
  flex: 1;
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
    animation: bcBarSlide 1.8s ease-in-out infinite;
  }
}

.bc-bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2b7bf3, #52a4ff);
  transition: width 0.25s ease;
}

.bc-bar-num {
  flex-shrink: 0;
  font-size: 21px;
  font-weight: 600;
  color: #1d6fe2;
  font-variant-numeric: tabular-nums;
}

@keyframes bcBarSlide {
  0% { left: -38%; }
  100% { left: 100%; }
}

.bc-error-strip {
  padding: 10px 14px;
  border-radius: 10px;
  background: #fff2f2;
  border: 1px solid #ffd6d6;
  color: #cf2a2a;
  font-size: 21px;
  line-height: 30px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bc-files-strip {
  display: flex;
  align-items: center;
  gap: 10px;
  overflow-x: auto;
  scrollbar-width: none;

  &::-webkit-scrollbar {
    display: none;
  }
}

.bc-file-chip {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 340px;
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid #dce5f2;
  background: #f8fbff;
  font-size: 20px;
  color: #304560;
}

.bc-file-badge {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 18px;
  font-weight: 600;

  &.is-pdf { background: #ffecec; color: #cf2a2a; }
  &.is-excel { background: #e8f7ee; color: #1a8a4b; }
  &.is-md { background: #e8f3ff; color: #1d6fe2; }
  &.is-sup { background: #f0eaff; color: #6b46c1; }
  &.is-img { background: #e9f9ef; color: #1a8a4b; }
  &.is-data { background: #fff4e5; color: #c26a00; }
  &.is-txt { background: #f2f4f7; color: #5a6d85; }
}

.bc-file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  min-width: 0;
}

.bc-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 4px;
}

.bc-btn {
  min-height: 58px;
  padding: 0 22px;
  border-radius: 12px;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #3a5270;
  font-size: 23px;
  font-weight: 500;
  white-space: nowrap;

  &.is-danger {
    border-color: #f5c6c6;
    background: #fff8f8;
    color: #cf2a2a;
  }

  &.is-warn {
    border-color: #ef6c00;
    background: #ef6c00;
    color: #ffffff;
  }

  &.is-primary {
    border-color: #2a7aff;
    background: #2a7aff;
    color: #ffffff;
  }

  &.is-detail {
    border-color: #c7daf8;
    background: #f0f6ff;
    color: #1d6fe2;
    font-weight: 600;
  }
}

.overview-files-pane {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
</style>
