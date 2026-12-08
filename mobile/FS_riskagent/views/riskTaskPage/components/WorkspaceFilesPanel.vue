<template>
  <div class="workspace-files-panel">
    <!-- 作用域切换：当前任务 / 主控汇总 / 全部 -->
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
        主控汇总 ({{ supervisorFiles.length }})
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

    <div v-if="!visibleFiles.length" class="files-empty">
      {{
        ['running', 'queued', 'waiting_human'].includes(task?.status)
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
          <div class="file-sub">
            <span v-if="file.sizeBytes">{{ formatFileSize(file.sizeBytes) }}</span>
            <span v-if="file.updatedAtStr">{{ file.updatedAtStr }}</span>
          </div>
        </div>
        <span class="file-action">
          预览
          <van-icon name="arrow" />
        </span>
      </div>
    </div>

    <!-- Base64 产物预览弹层 -->
    <van-popup
      v-model:show="previewVisible"
      position="bottom"
      round
      teleport="body"
      :style="{ height: '90vh' }"
      @closed="cleanupPreview"
    >
      <div class="preview-sheet">
        <div class="preview-header">
          <div class="preview-title-wrap">
            <span
              v-if="previewFile"
              class="file-badge"
              :class="fileBadge(previewFile).cls"
            >
              {{ fileBadge(previewFile).text }}
            </span>
            <span class="preview-title">{{ previewFile?.fileName || '产物预览' }}</span>
          </div>
          <van-icon name="cross" class="preview-close" @click="previewVisible = false" />
        </div>

        <div class="preview-body">
          <div v-if="previewLoading" class="preview-state">
            <van-loading size="24px" color="#2a7aff" />
            <span>正在加载产物内容...</span>
          </div>

          <div v-else-if="previewError" class="preview-state is-error">
            <span>{{ previewError }}</span>
          </div>

          <div v-else-if="previewKind === 'markdown'" class="preview-markdown">
            <MarkdownContent :content="previewText" />
          </div>

          <pre v-else-if="previewKind === 'text'" class="preview-text">{{ previewText }}</pre>

          <div v-else-if="previewKind === 'image' && previewDataUrl" class="preview-image-wrap">
            <van-image
              :src="previewDataUrl"
              fit="contain"
              class="preview-image"
              @click="imageZoomVisible = true"
            />
            <p class="preview-hint">点击图片可放大查看</p>
            <van-image-preview
              v-model:show="imageZoomVisible"
              teleport="body"
              :images="[previewDataUrl]"
              :show-index="false"
            />
          </div>

          <div v-else-if="previewKind === 'pdf'" class="preview-pdf-wrap">
            <div class="pdf-toolbar">
              <span class="pdf-tip">已通过 Base64 加载（{{ formatFileSize(previewSizeBytes) }}）</span>
              <div class="pdf-actions">
                <button
                  v-if="previewBlobUrl"
                  type="button"
                  class="pdf-btn is-primary"
                  @click="openBlobInNewWindow"
                >
                  新窗口打开
                </button>
                <button
                  v-if="previewBase64"
                  type="button"
                  class="pdf-btn"
                  @click="copyBase64"
                >
                  复制 Base64
                </button>
              </div>
            </div>
            <iframe
              v-if="previewBlobUrl"
              :src="previewBlobUrl"
              class="pdf-iframe"
              :title="previewFile?.fileName"
            />
            <div v-else class="preview-state">
              <span>当前容器暂不支持内嵌 PDF 渲染，后续接入文档中台后将自动调用中台预览。</span>
            </div>
          </div>

          <div v-else class="preview-state">
            <span>暂不支持直接预览该格式文件（{{ previewMediaType || '二进制' }}），已获取 Base64 数据供文档中台接入。</span>
          </div>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import { formatFileSize } from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskDisplay';
import { useWorkspaceFiles } from '@/pages/FS_riskagent/composables/riskTaskPage/useWorkspaceFiles';
import { useWorkspaceFilePreview } from '@/pages/FS_riskagent/composables/riskTaskPage/useWorkspaceFilePreview';

const props = defineProps({
  conversationId: { type: String, default: '' },
  task: { type: Object, default: null },
  allTasks: { type: Array, default: () => [] },
  workspaceFiles: { type: Array, default: () => [] },
});

const {
  fileScope,
  currentTaskFiles,
  supervisorFiles,
  visibleFiles,
  showScopeSwitch,
  fileBadge,
} = useWorkspaceFiles(props);

const {
  previewVisible,
  previewFile,
  previewLoading,
  previewError,
  previewKind,
  previewText,
  previewBase64,
  previewDataUrl,
  previewBlobUrl,
  previewMediaType,
  previewSizeBytes,
  imageZoomVisible,
  openPreview,
  cleanupPreview,
  openBlobInNewWindow,
  copyBase64,
} = useWorkspaceFilePreview(props);
</script>

<style scoped lang="scss">
.workspace-files-panel {
  padding: 20px 24px 36px;
}

.scope-tabs {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
  flex-wrap: wrap;

  .scope-tab {
    padding: 8px 20px;
    border-radius: 999px;
    border: 1px solid #d9e4f5;
    background: #ffffff;
    font-size: 22px;
    color: #5b6d85;

    &.active {
      background: #e8f2ff;
      border-color: #2a7aff;
      color: #1d6fe2;
      font-weight: 600;
    }
  }
}

.files-empty {
  padding: 64px 28px;
  text-align: center;
  font-size: 25px;
  line-height: 38px;
  color: #8494a7;
}

.file-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.file-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  background: #ffffff;
  border: 1px solid #e6edf7;
  border-radius: 14px;
  box-shadow: 0 2px 8px rgba(31, 45, 61, 0.04);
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

  .file-name {
    font-size: 26px;
    font-weight: 500;
    color: #1f2d3d;
    line-height: 34px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .file-sub {
    margin-top: 6px;
    display: flex;
    gap: 16px;
    font-size: 22px;
    color: #8c99ab;
  }
}

.file-action {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 24px;
  color: #2a7aff;
  font-weight: 500;
}

.preview-sheet {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f8fafd;
}

.preview-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 24px 28px;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;

  .preview-title-wrap {
    flex: 1;
    min-width: 0;
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .preview-title {
    font-size: 28px;
    font-weight: 600;
    color: #1f2d3d;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .preview-close {
    font-size: 36px;
    color: #6b778c;
    flex-shrink: 0;
  }
}

.preview-body {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
}

.preview-state {
  padding: 80px 32px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  text-align: center;
  font-size: 26px;
  line-height: 38px;
  color: #6b7c93;

  &.is-error {
    color: #cf2a2a;
  }
}

.preview-markdown {
  background: #ffffff;
  border-radius: 16px;
  padding: 24px;
  word-break: break-word;
}

.preview-text {
  margin: 0;
  padding: 22px;
  background: #ffffff;
  border-radius: 14px;
  font-size: 23px;
  line-height: 36px;
  color: #2c3e50;
  white-space: pre-wrap;
  word-break: break-all;
  font-family: Menlo, Monaco, Consolas, monospace;
}

.preview-image-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;

  .preview-image {
    width: 100%;
    max-height: 68vh;
    background: #ffffff;
    border-radius: 14px;
    overflow: hidden;
  }

  .preview-hint {
    font-size: 22px;
    color: #8c99ab;
  }
}

.preview-pdf-wrap {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 16px;

  .pdf-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    padding: 16px 20px;
    background: #ffffff;
    border-radius: 12px;

    .pdf-tip {
      font-size: 22px;
      color: #5b6d85;
    }

    .pdf-actions {
      display: flex;
      gap: 12px;
    }

    .pdf-btn {
      padding: 8px 18px;
      border-radius: 10px;
      font-size: 22px;
      border: 1px solid #d9e4f5;
      background: #ffffff;
      color: #365780;

      &.is-primary {
        border-color: #2a7aff;
        background: #2a7aff;
        color: #ffffff;
      }
    }
  }

  .pdf-iframe {
    flex: 1;
    width: 100%;
    min-height: 65vh;
    border: 1px solid #e6edf7;
    border-radius: 12px;
    background: #ffffff;
  }
}
</style>
