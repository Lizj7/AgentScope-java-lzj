<script setup>
import { ref } from 'vue'
import { useTaskMailDialog } from '@/composables/sessions/useTaskMailDialog'
import { formatFileSize, fileBadge, getMailFileKey } from '@/utils/fileHelper'

const props = defineProps({
  /** 任务信息（含 id、sessionId 等） */
  task: { type: Object, required: true },
  /** 会话 ID */
  id: { type: String },
  /** 工作区可见文件列表（用于邮件附件多选表格） */
  visibleFiles: { type: Array, default: () => [] },
})

const {
  mailDialogVisible,
  mailLoading,
  selectedMailFiles,
  isAllMailFilesSelected,
  isMailFilesIndeterminate,
  isMailFileSelected,
  toggleMailFile,
  toggleAllMailFiles,
  mailOperOption,
  selectedOperList,
  openMailDialog,
  mailRemoteMethod,
  handleMailConfirm,
} = useTaskMailDialog(props)

// 表单 ref 与校验规则
const mailFormRef = ref(null)
const mailFormRules = {
  selectedOperList: [
    { required: true, message: '请输入收件人', trigger: 'change' },
  ],
  selectedMailFiles: [
    {
      required: true,
      validator: (rule, value, callback) => {
        if (!Array.isArray(value) || value.length === 0) {
          callback(new Error('请至少选择一个文件'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
}

/** 切换文件勾选后同步清除"请至少选择一个文件"校验提示 */
function syncMailFileValidation() {
  if (selectedMailFiles.value.length > 0 && mailFormRef.value) {
    mailFormRef.value.clearValidate('selectedMailFiles')
  }
}

function onToggleFile(row) {
  toggleMailFile(row)
  syncMailFileValidation()
}

function onToggleAllFiles(checked) {
  toggleAllMailFiles(checked)
  syncMailFileValidation()
}

function mailRowClassName({ row }) {
  return isMailFileSelected(row) ? 'is-selected-mail-row' : ''
}

/** 发送前先校验表单，通过后再调用发送逻辑 */
async function onSend() {
  if (!mailFormRef.value) {
    return
  }
  await mailFormRef.value.validate((valid) => {
    if (valid) {
      handleMailConfirm()
    }
  })
}

defineExpose({ openMailDialog })
</script>

<template>
  <!-- 发送邮件弹窗 -->
  <el-dialog
    v-model="mailDialogVisible"
    title="发送邮件"
    width="640px"
    append-to-body
    draggable
    destroy-on-close
    :close-on-click-modal="false"
  >
    <el-form
      ref="mailFormRef"
      :model="{ selectedOperList, selectedMailFiles }"
      :rules="mailFormRules"
      label-position="top"
    >
      <!-- 收件人操作员多选（远程搜索，必填） -->
      <el-form-item label="收件人" prop="selectedOperList">
        <el-select
          v-model="selectedOperList"
          multiple
          filterable
          remote
          clearable
          placeholder="请输入操作员或编号搜索"
          :remote-method="mailRemoteMethod"
          :loading="mailLoading"
          :reserve-keyword="false"
          collapse-tags
          collapse-tags-tooltip
          :max-collapse-tags="3"
        >
          <el-option
            v-for="v in mailOperOption"
            :key="v.operNo"
            :label="v.operName + '-' + v.operNo"
            :value="v.operNo"
          />
        </el-select>
      </el-form-item>

      <!-- 工作区产物文件列表（多选，默认勾选 PDF 与 Excel，必填） -->
      <el-form-item prop="selectedMailFiles">
        <template #label>
          <div class="mail-file-label-row">
            <span>选择文件</span>
            <span class="mail-file-count">已选 {{ selectedMailFiles.length }} 个</span>
          </div>
        </template>
        <el-table
          :data="visibleFiles"
          :row-key="getMailFileKey"
          :row-class-name="mailRowClassName"
          class="mail-file-table"
          style="width: 100%"
          max-height="300"
          empty-text="暂无可发送的工作区产物文件"
          @row-click="onToggleFile"
        >
          <el-table-column width="44" align="center">
            <template #header>
              <el-checkbox
                :model-value="isAllMailFilesSelected"
                :indeterminate="isMailFilesIndeterminate"
                :disabled="!visibleFiles.length"
                aria-label="全选文件"
                @change="onToggleAllFiles"
              />
            </template>
            <template #default="{ row }">
              <el-checkbox
                :model-value="isMailFileSelected(row)"
                :aria-label="`选择 ${row.fileName}`"
                @click.stop
                @change="onToggleFile(row)"
              />
            </template>
          </el-table-column>
          <el-table-column prop="fileName" label="文件名" show-overflow-tooltip />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <span class="wb-file-badge" :class="fileBadge(row).cls">
                {{ fileBadge(row).text }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="100">
            <template #default="{ row }">
              {{ row.sizeBytes ? formatFileSize(row.sizeBytes) : '-' }}
            </template>
          </el-table-column>
        </el-table>
      </el-form-item>
    </el-form>

    <template #footer>
      <div style="display: flex; justify-content: flex-end">
        <el-button @click="mailDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="mailLoading" @click="onSend">
          发送
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
/* 表单项标签 */
:deep(.el-form-item__label) {
  width: 100%;
  font-weight: 700;
  font-size: 13.5px;
  color: #1e2e42;
  padding-bottom: 4px;
}

.mail-file-label-row {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.mail-file-count {
  font-size: 12px;
  font-weight: 400;
  color: #7c8da6;
}

/* 收件人下拉框 */
:deep(.el-select__wrapper) {
  border-radius: 8px;
}

/* 邮件弹窗文件选择表格：无边框 + 自定义表头 */
.mail-file-table {
  border: 1px solid #edf2f8;
  border-radius: 8px;
  overflow: hidden;

  :deep(.el-table__inner-wrapper) {
    border: none;
  }
  :deep(.el-table__header-wrapper) {
    th.el-table__cell {
      background: #f5f7fa;
      color: #1e2e42;
      font-weight: 700;
      font-size: 13px;
      border-bottom: 1px solid #ebeef5;
    }
  }
  :deep(.el-table__body-wrapper) {
    .el-table__cell {
      border-right: none;
      border-bottom: 1px solid #f0f3f8;
      cursor: pointer;
    }
    tr.is-selected-mail-row > td.el-table__cell {
      background: #f0f7ff;
    }
  }
  :deep(.el-table__body) {
    tr:last-child .el-table__cell {
      border-bottom: none;
    }
  }
}

/* 文件类型标签 */
.wb-file-badge {
  font-size: 10px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 4px;
  flex-shrink: 0;

  &.is-pdf { background: #fff0ee; color: #cf2e2e; }
  &.is-excel { background: #e8f7ee; color: #1a8a4b; }
  &.is-sup { background: #e8f1ff; color: #245fd6; }
  &.is-md { background: #ebf8f2; color: #18864b; }
  &.is-img { background: #f3ecff; color: #6c3fd1; }
  &.is-data { background: #fff7e6; color: #c76b00; }
  &.is-txt { background: #f1f4f9; color: #5c6e85; }
}
</style>
