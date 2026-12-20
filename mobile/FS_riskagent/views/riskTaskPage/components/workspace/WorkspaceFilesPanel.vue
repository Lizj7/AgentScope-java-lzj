<template>
  <div class="workspace-files-panel">
    <!-- 顶部标题工具栏：第一行 标题+当前任务提示+发送邮件；第二行 作用域胶囊切换 -->
    <div class="panel-toolbar">
      <div class="toolbar-top-row">
        <div class="toolbar-title">
          <span class="toolbar-title-text">工作区产物</span>
          <span class="toolbar-count">{{ visibleFiles.length }}</span>
          <span
            v-if="fileScope === 'current' && task?.title"
            class="toolbar-task-tag"
          >
            {{ task.title }}
          </span>
        </div>

        <button
          v-if="canSendMail"
          type="button"
          class="toolbar-mail-btn"
          @click="mailDrawerVisible = true"
        >
          发送邮件
        </button>
      </div>

      <div v-if="showScopeSwitch" class="scope-tabs">
        <button
          type="button"
          class="scope-tab"
          :class="{ active: fileScope === 'current' }"
          @click="fileScope = 'current'"
        >
          当前任务 ({{ currentTaskFiles.length }})
        </button>
        <button
          v-if="supervisorFiles.length > 0"
          type="button"
          class="scope-tab"
          :class="{ active: fileScope === 'supervisor' }"
          @click="fileScope = 'supervisor'"
        >
          汇总 ({{ supervisorFiles.length }})
        </button>
        <button
          type="button"
          class="scope-tab"
          :class="{ active: fileScope === 'all' }"
          @click="fileScope = 'all'"
        >
          全部 ({{ workspaceFiles.length }})
        </button>
      </div>
    </div>

    <!-- 产物列表滚动区 -->
    <div ref="listScrollRef" class="file-list-scroll">
      <div v-if="!visibleFiles.length" class="files-empty">
        {{
          fileScope === 'current' && ['running', 'waiting_async_job', 'queued', 'waiting_human'].includes(task?.status)
            ? '任务产物（PDF 报告、Markdown 汇总等）生成后将在此展示，点击可预览。'
            : '当前筛选范围内暂无工作区产物文件。'
        }}
      </div>

      <div v-else class="file-list">
        <div
          v-for="file in visibleFiles"
          :key="file.target"
          class="file-row"
          @click="openPreview(file)"
        >
          <span class="file-badge" :class="fileBadge(file).cls">
            {{ fileBadge(file).text }}
          </span>
          <div class="file-meta">
            <div class="file-name">{{ file.fileName }}</div>
            <div v-if="file.sizeBytes" class="file-size">{{ formatFileSize(file.sizeBytes) }}</div>
          </div>
          <button
            type="button"
            class="file-preview-btn"
            @click.stop="openPreview(file)"
          >
            预览
          </button>
        </div>
      </div>
    </div>

    <!-- 发送邮件弹框 -->
    <SendMailDrawer
      v-model:show="mailDrawerVisible"
      :files="visibleFiles"
      :conversationId="conversationId"
      :sessionId="task?.id || ''"
    />
  </div>
</template>

<script setup>
import { computed, ref, toRefs, watch } from 'vue';
import { formatFileSize } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { useWorkspaceFiles } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkspaceFiles';
import { useWorkspaceFilePreview } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkspaceFilePreview';
import SendMailDrawer from './SendMailDrawer.vue';

const props = defineProps({
  conversationId: { type: String, default: '' },
  task: { type: Object, default: null },
  allTasks: { type: Array, default: () => [] },
  workspaceFiles: { type: Array, default: () => [] },
  initialScope: { type: String, default: 'current' },
  scopeTick: { type: Number, default: 0 },
});

const { conversationId, task } = toRefs(props);

const {
  fileScope,
  currentTaskFiles,
  supervisorFiles,
  visibleFiles,
  showScopeSwitch,
  fileBadge,
} = useWorkspaceFiles(props);

// 有可发送文件时允许打开发送邮件弹窗（当前任务运行中且在当前任务筛选下隐藏）
const canSendMail = computed(() => {
  if (!visibleFiles.value.length) return false;
  if (fileScope.value === 'current' && ['running', 'waiting_async_job', 'queued', 'waiting_human'].includes(task.value?.status)) {
    return false;
  }
  return true;
});

// 发送邮件弹框显隐
const mailDrawerVisible = ref(false);
const listScrollRef = ref(null);

// 切换任务或作用域时滚动回文件列表顶部，确保用户立即看到联动结果
watch(
  () => [props.task?.id, fileScope.value, props.scopeTick],
  () => {
    if (listScrollRef.value) {
      listScrollRef.value.scrollTop = 0;
    }
  }
);

const { openPreview } = useWorkspaceFilePreview(conversationId, task);
</script>

<style scoped lang="scss">
.workspace-files-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #ffffff;
}

.panel-toolbar {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px 24px 16px;
  border-bottom: 1px solid #edf2f8;
}

.toolbar-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-width: 0;
}

.toolbar-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.toolbar-title-text {
  font-family: PingFangSC-Semibold;
  font-size: 26px;
  font-weight: 600;
  color: #1f2d3d;
  white-space: nowrap;
  flex-shrink: 0;
}

.toolbar-count {
  min-width: 32px;
  height: 32px;
  padding: 0 10px;
  border-radius: 999px;
  background: #eef3fa;
  color: #4f6785;
  font-size: 20px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  flex-shrink: 0;
}

.toolbar-task-tag {
  min-width: 0;
  max-width: 240px;
  padding: 2px 12px;
  border-radius: 999px;
  background: #f0f6ff;
  color: #1d6fe2;
  font-size: 20px;
  line-height: 28px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.scope-tabs {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.scope-tab {
  padding: 6px 14px;
  border-radius: 999px;
  border: 1px solid #d9e4f5;
  background: #f7faff;
  font-size: 20px;
  line-height: 26px;
  color: #5b6d85;
  white-space: nowrap;

  &.active {
    background: #e8f2ff;
    border-color: #2a7aff;
    color: #1d6fe2;
    font-weight: 600;
  }
}

.toolbar-mail-btn {
  flex-shrink: 0;
  padding: 6px 16px;
  border-radius: 10px;
  border: 1px solid #c7daf8;
  background: #f4f9ff;
  color: #1d6fe2;
  font-size: 22px;
  font-weight: 500;
  line-height: 28px;
  white-space: nowrap;
}

.file-list-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 24px 28px;
}

.files-empty {
  padding: 48px 24px;
  text-align: center;
  font-size: 24px;
  line-height: 36px;
  color: #8494a7;
}

.file-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.file-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  background: #fafcff;
  border: 1px solid #e4edf8;
  border-radius: 14px;
}

.file-badge {
  flex-shrink: 0;
  padding: 4px 12px;
  border-radius: 8px;
  font-size: 20px;
  font-weight: 600;
  line-height: 26px;

  &.is-sup {
    background: #f0eaff;
    color: #6b46c1;
  }
  &.is-pdf {
    background: #ffecec;
    color: #cf2a2a;
  }
  &.is-md {
    background: #e8f3ff;
    color: #1d6fe2;
  }
  &.is-img {
    background: #e9f9ef;
    color: #1a8a4b;
  }
  &.is-excel {
    background: #e8f7ee;
    color: #1a8a4b;
  }
  &.is-data {
    background: #fff4e5;
    color: #c26a00;
  }
  &.is-txt {
    background: #f2f4f7;
    color: #5a6d85;
  }
}

.file-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: baseline;
  gap: 10px;

  .file-name {
    flex: 1;
    min-width: 0;
    font-size: 24px;
    font-weight: 500;
    color: #1f2d3d;
    line-height: 32px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .file-size {
    flex-shrink: 0;
    font-size: 20px;
    color: #8c99ab;
    white-space: nowrap;
  }
}

.file-preview-btn {
  flex-shrink: 0;
  padding: 8px 20px;
  border-radius: 10px;
  border: 1px solid #c7daf8;
  background: #f0f7ff;
  color: #1d6fe2;
  font-size: 22px;
  font-weight: 500;
  line-height: 26px;
  white-space: nowrap;
}
</style>
