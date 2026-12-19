<template>
  <van-popup
    v-model:show="show"
    position="bottom"
    round
    teleport="body"
    :z-index="2300"
    :style="{ height: '80vh' }"
  >
    <div class="mail-drawer">
      <!-- 顶栏 -->
      <header class="mail-header">
        <strong class="mail-title">发送邮件</strong>
        <van-icon name="cross" class="mail-close" @click="show = false" />
      </header>

      <div class="mail-body">
        <!-- 收件人搜索多选区 -->
        <section class="mail-section">
          <div class="section-label">
            <span>选择收件人</span>
            <span class="section-count">已选 {{ selectedOperList.length }} 人</span>
          </div>

          <!-- 已选标签 -->
          <div v-if="selectedOperList.length" class="oper-tags">
            <span
              v-for="oper in selectedOperList"
              :key="oper.operNo"
              class="oper-tag"
            >
              {{ oper.operName }}-{{ oper.operNo }}
              <van-icon name="cross" class="oper-tag-close" @click.stop="removeOper(oper.operNo)" />
            </span>
          </div>

          <!-- 搜索框 -->
          <van-search
            v-model="operKeyword"
            placeholder="请输入操作员或编号搜索"
            shape="round"
            class="oper-search"
            @update:model-value="onKeywordInput"
          />

          <!-- 搜索结果列表 -->
          <div class="oper-result-panel">
            <div v-if="operLoading" class="oper-loading">
              <van-loading size="20px" color="#2a7aff" />
              <span>正在搜索...</span>
            </div>
            <div v-else-if="!operList.length" class="oper-empty">
              暂无收件人数据
            </div>
            <div v-else>
              <div
                v-for="oper in operList"
                :key="oper.operNo"
                class="oper-check-row"
                :class="{ 'is-selected': isSelected(oper.operNo) }"
                @click="toggleOper(oper)"
              >
                <van-icon
                  :name="isSelected(oper.operNo) ? 'checked' : 'circle'"
                  class="oper-check-icon"
                  :color="isSelected(oper.operNo) ? '#2a7aff' : '#c0c8d4'"
                />
                <span class="oper-name">{{ oper.operName }}</span>
                <span class="oper-no">{{ oper.operNo }}</span>
              </div>
            </div>
          </div>
        </section>

        <!-- 文件勾选区 -->
        <section class="mail-section">
          <div class="section-label">
            <span>选择文件</span>
            <span class="section-count">已选 {{ checkedFileTargets.length }} 个</span>
          </div>
          <div v-if="!files.length" class="section-empty">暂无可发送的工作区产物文件</div>
          <div v-else class="file-check-scroll">
            <div
              v-for="file in files"
              :key="getFileKey(file)"
              class="file-check-row"
              :class="{ 'is-selected': isFileChecked(file) }"
              @click="toggleFileCheck(file)"
            >
              <van-icon
                :name="isFileChecked(file) ? 'checked' : 'circle'"
                class="file-check-icon"
                :color="isFileChecked(file) ? '#2a7aff' : '#c0c8d4'"
              />
              <span class="file-badge" :class="fileBadgeClass(file)">
                {{ fileBadgeText(file) }}
              </span>
              <span class="file-check-name">{{ file.fileName }}</span>
              <span v-if="file.sizeBytes" class="file-check-size">{{ formatFileSize(file.sizeBytes) }}</span>
            </div>
          </div>
        </section>
      </div>

      <!-- 底部发送按钮 -->
      <footer class="mail-footer">
        <van-button
          type="primary"
          block
          :loading="sending"
          :disabled="!canSend"
          loading-type="spinner"
          @click="handleSend"
        >
          确定
        </van-button>
      </footer>
    </div>
  </van-popup>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { useMailReport } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useMailReport';
import { formatFileSize } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';

const props = defineProps({
  // 工作区产物文件列表
  files: { type: Array, default: () => [] },
  // 当前会话 ID
  conversationId: { type: String, default: '' },
  // 当前任务 ID（作为 sessionId）
  sessionId: { type: String, default: '' },
});

const show = defineModel('show', { type: Boolean, default: false });

const {
  operKeyword,
  operList,
  operLoading,
  selectedOperList,
  searchOper,
  toggleOper,
  removeOper,
  isSelected,
  clearSelected,
  sending,
  sendMail,
  fetchAdminOperNo,
} = useMailReport();

// 默认勾选发送的产物扩展名（PDF 与 Excel）
const DEFAULT_CHECKED_EXTS = ['.pdf', '.xlsx', '.xls'];

// 选中的文件唯一标识集合（多选，用 target 避免文件名重复导致误选）
const checkedFileTargets = ref([]);

function getFileKey(file) {
  return file?.target || file?.fileName || '';
}

function isDefaultCheckedFile(file) {
  const name = (file?.fileName || '').toLowerCase();
  return DEFAULT_CHECKED_EXTS.some((ext) => name.endsWith(ext));
}

function getDefaultCheckedTargets(fileList) {
  const seen = new Set();
  const result = [];
  for (const file of fileList || []) {
    const key = getFileKey(file);
    if (key && isDefaultCheckedFile(file) && !seen.has(key)) {
      seen.add(key);
      result.push(key);
    }
  }
  return result;
}

function isFileChecked(file) {
  return checkedFileTargets.value.includes(getFileKey(file));
}

// 弹框打开时初始化默认勾选（PDF / Excel），重置收件人并预加载管理员操作员编号
watch(
  () => show.value,
  (val) => {
    if (val) {
      checkedFileTargets.value = getDefaultCheckedTargets(props.files);
      operKeyword.value = '';
      operList.value = [];
      selectedOperList.value = [];
      clearSelected();
      fetchAdminOperNo();
    }
  }
);

// 弹窗打开期间文件列表刷新时：保留仍存在的已选项；若此前为空且刚加载出文件则应用默认勾选
watch(
  () => props.files,
  (newFiles, oldFiles) => {
    if (!show.value) return;
    const validKeys = new Set((newFiles || []).map(getFileKey).filter(Boolean));
    const kept = checkedFileTargets.value.filter((key) => validKeys.has(key));
    if (!kept.length && !(oldFiles || []).length && (newFiles || []).length) {
      checkedFileTargets.value = getDefaultCheckedTargets(newFiles);
      return;
    }
    checkedFileTargets.value = kept;
  }
);

// 搜索关键词输入
function onKeywordInput(val) {
  searchOper(val);
}

// 是否可发送
const canSend = computed(
  () => checkedFileTargets.value.length > 0 && selectedOperList.value.length > 0
);

// 文件类型徽标
function fileBadgeText(file) {
  const name = (file?.fileName || '').toLowerCase();
  if (name.endsWith('.pdf')) return 'PDF';
  if (name.endsWith('.xlsx') || name.endsWith('.xls')) return 'Excel';
  if (name.endsWith('.md')) return 'MD';
  if (name.endsWith('.png') || name.endsWith('.jpg') || name.endsWith('.jpeg')) return '图片';
  if (name.endsWith('.json') || name.endsWith('.csv')) return '数据';
  return '文本';
}
function fileBadgeClass(file) {
  const name = (file?.fileName || '').toLowerCase();
  if (name.endsWith('.pdf')) return 'is-pdf';
  if (name.endsWith('.xlsx') || name.endsWith('.xls')) return 'is-excel';
  if (name.endsWith('.md')) return 'is-md';
  if (name.endsWith('.png') || name.endsWith('.jpg') || name.endsWith('.jpeg')) return 'is-img';
  if (name.endsWith('.json') || name.endsWith('.csv')) return 'is-data';
  return 'is-txt';
}

// 切换文件多选状态（点击整行）
function toggleFileCheck(file) {
  const key = getFileKey(file);
  if (!key) return;
  const idx = checkedFileTargets.value.indexOf(key);
  if (idx >= 0) {
    checkedFileTargets.value.splice(idx, 1);
  } else {
    checkedFileTargets.value.push(key);
  }
}

// 发送邮件：支持多选文件同封发送
async function handleSend() {
  if (!canSend.value) return;
  const selectedKeySet = new Set(checkedFileTargets.value);
  const selectedFiles = (props.files || []).filter((f) => selectedKeySet.has(getFileKey(f)));
  if (!selectedFiles.length) return;
  const firstFile = selectedFiles[0];
  const receiverOperList = selectedOperList.value.map((o) => o.operNo);
  const ok = await sendMail({
    conversationId: props.conversationId,
    sessionId: firstFile?.sessionId || props.sessionId,
    fileName: firstFile?.fileName || '',
    fileNames: selectedFiles.map((f) => f.fileName).filter(Boolean),
    files: selectedFiles.map((f) => ({
      target: f.target || '',
      sessionId: f.sessionId || props.sessionId || '',
      fileName: f.fileName || '',
    })),
    receiverOperList,
  });
  if (!ok) return;
  show.value = false;
}
</script>

<style scoped lang="scss">
.mail-drawer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f6f8fc;
}

.mail-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24px 28px;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;

  .mail-title {
    font-size: 30px;
    font-weight: 600;
    color: #1f2d3d;
  }

  .mail-close {
    font-size: 36px;
    color: #6b778c;
  }
}

.mail-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px;
}

.mail-section {
  margin-bottom: 20px;
  background: #ffffff;
  border-radius: 16px;
  padding: 20px;
  border: 1px solid #e6edf7;

  .section-label {
    display: flex;
    align-items: center;
    justify-content: space-between;
    font-size: 26px;
    font-weight: 600;
    color: #1f2d3d;
    margin-bottom: 16px;

    .section-count {
      font-size: 22px;
      font-weight: 400;
      color: #8c99ab;
    }
  }

  .section-empty {
    padding: 32px 0;
    text-align: center;
    font-size: 24px;
    color: #8494a7;
  }
}

// 文件勾选行
.file-check-scroll {
  // max-height: 330px;
  // overflow-y: auto;
}

.file-check-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 12px;
  border-radius: 10px;
  border-bottom: 1px solid #f2f5fa;

  &:last-child {
    border-bottom: none;
  }

  &.is-selected {
    background: #f0f7ff;
  }

  .file-check-icon {
    flex-shrink: 0;
    font-size: 28px;
  }

  .file-badge {
    flex-shrink: 0;
    padding: 4px 12px;
    border-radius: 8px;
    font-size: 20px;
    font-weight: 600;
    line-height: 26px;
    margin-right: 6px;

    &.is-pdf {
      background: #ffecec;
      color: #cf2a2a;
    }
    &.is-excel {
      background: #e8f7ee;
      color: #1a8a4b;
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

  .file-check-name {
    flex: 1;
    min-width: 0;
    font-size: 24px;
    color: #1f2d3d;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .file-check-size {
    flex-shrink: 0;
    font-size: 22px;
    color: #8c99ab;
  }
}

// 已选收件人标签
.oper-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 16px;

  .oper-tag {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 6px 14px;
    border-radius: 999px;
    background: #e8f2ff;
    color: #1d6fe2;
    font-size: 22px;
    font-weight: 500;

    .oper-tag-close {
      font-size: 24px;
      color: #1d6fe2;
    }
  }
}

// 搜索框
.oper-search {
  padding: 0 !important;
  margin-bottom: 12px;
}

// 搜索结果面板
.oper-result-panel {
  border-radius: 12px;
  border: 1px solid #e6edf7;
  background: #ffffff;
  max-height: 325px;
  overflow-y: auto;

  .oper-loading {
    padding: 32px 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 12px;
    font-size: 24px;
    color: #8494a7;
  }

  .oper-empty {
    padding: 32px 0;
    text-align: center;
    font-size: 24px;
    color: #8494a7;
  }
}

.oper-check-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 20px;
  border-bottom: 1px solid #f2f5fa;

  &:last-child {
    border-bottom: none;
  }

  &.is-selected {
    background: #f0f7ff;
  }

  .oper-check-icon {
    flex-shrink: 0;
    font-size: 28px;
  }

  .oper-name {
    font-size: 24px;
    color: #1f2d3d;
  }

  .oper-no {
    margin-left: auto;
    font-size: 22px;
    color: #8c99ab;
  }
}

// 底部发送
.mail-footer {
  flex-shrink: 0;
  padding: 20px 24px 32px;
  background: #ffffff;
  border-top: 1px solid #ebeff5;
}
</style>
