<template>
  <aside class="chat-history" aria-label="聊天历史">
    <div class="chat-history-heading">
      <img
        class="agent-task-img"
        src="@/assets/images/modules/agent/history.svg"
        alt=""
      />
      <strong v-if="!isCollapse">对话历史</strong>
      <span v-if="!isCollapse && unreadCount > 0 && historyTab === 'active'" class="history-unread-badge">
        {{ unreadCount > 99 ? '99+' : unreadCount }}
      </span>
      <el-icon
        v-if="!isCollapse"
        size="18px"
        title="发起新对话"
        @click="newConversation"
      >
        <Plus />
      </el-icon>
    </div>

    <!-- 正常对话 / 已归档 切换 -->
    <div v-if="!isCollapse" class="history-tabs" role="tablist">
      <button
        type="button"
        class="history-tab-btn"
        :class="{ active: historyTab === 'active' }"
        @click="switchTab('active')"
      >
        全部
      </button>
      <button
        type="button"
        class="history-tab-btn"
        :class="{ active: historyTab === 'archived' }"
        @click="switchTab('archived')"
      >
        已归档
      </button>
    </div>

    <div v-if="!isCollapse" class="history-search">
      <HzInput
        v-model="historyQuery"
        placeholder="搜索对话"
        clearable
        aria-label="搜索聊天历史"
      >
        <template #prefix>
          <el-icon class="el-input__icon"><Search /></el-icon>
        </template>
      </HzInput>
    </div>

    <div v-if="!isCollapse && !loading && conversations.length === 0" class="empty-state-container">
      <p class="form-hint">
        {{
          historyQuery.trim()
            ? '未找到匹配的历史对话'
            : historyTab === 'archived'
              ? '暂无已归档对话'
              : '暂无历史对话'
        }}
      </p>
    </div>

    <ul v-if="!isCollapse && conversations.length > 0" class="chat-history-list">
      <li
        v-for="item in conversations"
        :key="item.id"
        class="chat-history-item"
        :class="{
          active: route.query?.conversation === item.id,
          'is-unread': isUnread(item)
        }"
        :title="itemTooltip(item)"
        @click="open(item)"
      >
        <span class="history-status-dot" :class="statusDotClass(item)" :title="statusDotTitle(item)" />
        <span class="history-item-title">{{ item.title || '新对话' }}</span>
        <span class="history-item-time">{{ formatRelativeTime(item.updatedAtStr || item.updatedAt) }}</span>
        <span class="history-item-actions" @click.stop>
          <button
            type="button"
            class="history-icon-btn"
            title="重命名"
            @click="handleRename(item)"
          >
            <el-icon :size="13"><EditPen /></el-icon>
          </button>
          <button
            v-if="historyTab === 'active'"
            type="button"
            class="history-icon-btn"
            title="归档会话"
            @click="handleArchive(item)"
          >
            <el-icon :size="13"><FolderAdd /></el-icon>
          </button>
          <button
            v-else
            type="button"
            class="history-icon-btn"
            title="还原会话"
            @click="handleUnarchive(item)"
          >
            <el-icon :size="13"><RefreshLeft /></el-icon>
          </button>
        </span>
      </li>
    </ul>

    <!-- 重命名对话弹窗 -->
    <el-dialog
      v-model="renameDialogVisible"
      title="重命名对话"
      width="420px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-input
        v-model="renameInputValue"
        placeholder="请输入新的会话标题"
        maxlength="120"
        show-word-limit
        clearable
        @keyup.enter="confirmRename"
      />
      <template #footer>
        <el-button @click="renameDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="renameSubmitting" @click="confirmRename">确定</el-button>
      </template>
    </el-dialog>
  </aside>
</template>

<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import { ElMessage } from 'element-plus';
import { EditPen, FolderAdd, RefreshLeft } from '@element-plus/icons-vue';
import useAgentStore from "@/stores/base/agent";
import {
  agentConversation,
  archiveConversation,
  unarchiveConversation,
  renameConversation
} from "@/apis/agent";

const props = defineProps({
  isClose: Boolean
});

const route = useRoute();
const loading = ref(false);
const historyQuery = ref('');
const agentStore = useAgentStore();
const isCollapse = ref(props.isClose);
const { conversations, chatHistoryId, historyTab, historyRefreshTick } = storeToRefs(agentStore);

let searchTimer = null;
let pollTimer = null;
let fetchSeq = 0;

// 重命名对话弹窗状态
const renameDialogVisible = ref(false);
const renameInputValue = ref('');
const renameTargetItem = ref(null);
const renameSubmitting = ref(false);

const isUnread = (item) =>
  Boolean(item && (item.hasUnreadResult || item.readStatus === 1) && route.query?.conversation !== item.id);

const unreadCount = computed(() =>
  (conversations.value || []).filter(item => isUnread(item)).length
);

const statusDotClass = (item) => {
  if ((item.runningTaskCount || 0) > 0 || (item.queuedTaskCount || 0) > 0) {
    return 'is-running';
  }
  if ((item.waitingHumanCount || 0) > 0) {
    return 'is-waiting';
  }
  if (isUnread(item)) {
    return 'is-unread';
  }
  return 'is-idle';
};

const statusDotTitle = (item) => {
  const running = item.runningTaskCount || 0;
  const queued = item.queuedTaskCount || 0;
  if (running > 0 || queued > 0) {
    const parts = [];
    if (running > 0) {
      parts.push(`运行中 ${running}`);
    }
    if (queued > 0) {
      parts.push(`排队 ${queued}`);
    }
    return parts.join(' · ');
  }
  if ((item.waitingHumanCount || 0) > 0) {
    return '有子任务等待人工确认';
  }
  if (isUnread(item)) {
    return '分析已完成，点击查看新结果';
  }
  return '';
};

const itemTooltip = (item) => {
  const status = statusDotTitle(item);
  return status ? `${item.title || '新对话'}（${status}）` : (item.title || '新对话');
};

const formatRelativeTime = (ts) => {
  if (!ts) {
    return '';
  }
  const normalized = typeof ts === 'string' ? ts.replace(' ', 'T') : ts;
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const diffMs = Date.now() - date.getTime();
  const diffMin = Math.floor(diffMs / 60000);
  if (diffMin < 1) {
    return '刚刚';
  }
  if (diffMin < 60) {
    return `${diffMin}分钟前`;
  }
  const diffHour = Math.floor(diffMin / 60);
  if (diffHour < 24) {
    return `${diffHour}小时前`;
  }
  const diffDay = Math.floor(diffHour / 24);
  if (diffDay === 1) {
    return '昨天';
  }
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${mm}-${dd}`;
};

async function fetchConversations(silent = false) {
  const seq = ++fetchSeq;
  if (!silent) {
    loading.value = true;
  }
  try {
    const params = {
      archived: historyTab.value === 'archived',
    };
    const kw = historyQuery.value.trim();
    if (kw) {
      params.keyword = kw;
    }
    const data = await agentConversation(params);
    if (seq !== fetchSeq) {
      return;
    }
    const list = Array.isArray(data?.result) ? data.result : [];
    agentStore.setConversations(list);
  } catch (err) {
    // 静默轮询失败不打断用户当前操作
  } finally {
    if (seq === fetchSeq && !silent) {
      loading.value = false;
    }
  }
}

function switchTab(tab) {
  if (historyTab.value === tab) {
    return;
  }
  agentStore.setHistoryTab(tab);
  fetchConversations(false);
}

function newConversation() {
  agentStore.setIsNewChat(true);
  agentStore.setChatHistoryId('');
}

function open(item) {
  if (!item?.id) {
    return;
  }
  // 前端立即乐观清除未读提醒，后端 GET /conversations/{id} 同步持久化已读
  if (item.hasUnreadResult || item.readStatus === 1) {
    agentStore.setConversations(
      conversations.value.map(c =>
        c.id === item.id ? { ...c, readStatus: 0, hasUnreadResult: false } : c
      )
    );
  }
  if (chatHistoryId.value !== item.id) {
    agentStore.setMainLoad(true);
  }
  agentStore.setChatHistoryId(item.id);
}

function handleRename(item) {
  renameTargetItem.value = item;
  renameInputValue.value = item.title || '';
  renameDialogVisible.value = true;
}

async function confirmRename() {
  const item = renameTargetItem.value;
  if (!item) {
    return;
  }
  const newTitle = (renameInputValue.value || '').trim();
  if (!newTitle) {
    ElMessage.warning('标题不能为空');
    return;
  }
  if (newTitle.length > 120) {
    ElMessage.warning('标题长度不能超过 120 字');
    return;
  }
  if (newTitle === item.title) {
    renameDialogVisible.value = false;
    return;
  }
  renameSubmitting.value = true;
  try {
    await renameConversation(item.id, newTitle);
    ElMessage.success('重命名成功');
    renameDialogVisible.value = false;
    await fetchConversations(true);
  } catch (err) {
    ElMessage.error('重命名失败');
  } finally {
    renameSubmitting.value = false;
  }
}

async function handleArchive(item) {
  try {
    await archiveConversation(item.id);
    ElMessage.success('已归档，可在“已归档”中随时还原');
    if (route.query?.conversation === item.id) {
      newConversation();
    }
    await fetchConversations(true);
  } catch (err) {
    ElMessage.error('归档失败');
  }
}

async function handleUnarchive(item) {
  try {
    await unarchiveConversation(item.id);
    ElMessage.success('已还原至全部对话');
    await fetchConversations(true);
  } catch (err) {
    ElMessage.error('还原失败');
  }
}

const handleVisibilityChange = () => {
  if (document.visibilityState === 'visible') {
    fetchConversations(true);
  }
};

watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  }
);

watch(historyQuery, () => {
  window.clearTimeout(searchTimer);
  searchTimer = window.setTimeout(() => {
    fetchConversations(false);
  }, 280);
});

watch(historyRefreshTick, () => {
  fetchConversations(true);
});

onMounted(() => {
  fetchConversations(false);
  pollTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible' && !isCollapse.value) {
      fetchConversations(true);
    }
  }, 10000);
  document.addEventListener('visibilitychange', handleVisibilityChange);
});

onBeforeUnmount(() => {
  window.clearTimeout(searchTimer);
  window.clearInterval(pollTimer);
  document.removeEventListener('visibilitychange', handleVisibilityChange);
});
</script>

<style scoped lang="scss">
.chat-history {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 10px 0;
  font-size: 13px;
}

.chat-history-heading {
  display: flex;
  align-items: center;
  padding: 8px 12px;
  color: #34465e;
  background: #ffffff90;
  border-radius: 7px;
  line-height: 1;
}

.chat-history-heading strong {
  margin-left: 8px;
  font-weight: 600;
}

.history-unread-badge {
  margin-left: 6px;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 999px;
  background: #1ea85a;
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  line-height: 17px;
  text-align: center;
}

.chat-history-heading > .el-icon {
  width: 22px;
  height: 22px;
  display: grid;
  place-items: center;
  margin-left: auto;
  padding: 0;
  border-radius: 5px;
  color: #607591;
  cursor: pointer;

  &:hover {
    background: #eaf1fb;
    color: #1d6fe2;
  }
}

.history-tabs {
  display: flex;
  gap: 4px;
  padding: 4px 12px 6px;
}

.history-tab-btn {
  flex: 1;
  border: 1px solid transparent;
  background: #f2f5fa;
  color: #64768e;
  font-size: 12px;
  padding: 4px 0;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    color: #2564d8;
  }
  &.active {
    background: #ffffff;
    border-color: #d7e4f6;
    color: #1d6fe2;
    font-weight: 600;
    box-shadow: 0 1px 2px rgba(32, 62, 108, 0.06);
  }
}

.history-search {
  padding: 2px 12px 6px;
  line-height: 0;
}

.history-search :deep(.el-input__wrapper) {
  justify-content: space-between;
}

.chat-history .form-hint {
  padding: 10px 14px;
  margin: 0;
  font-size: 12px;
  color: #93a3b8;
}

.chat-history-list {
  list-style: none;
  margin: 0;
  padding: 0 6px;
  max-height: 34vh;
  min-height: 150px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.chat-history-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 7px;
  width: 100%;
  min-width: 0;
  padding: 9px 10px;
  margin-bottom: 2px;
  border-radius: 7px;
  color: #5b6d85;
  background: transparent;
  text-align: left;
  font-size: 13px;
  cursor: pointer;
  height: 35px;
  line-height: 35px;
  transition: background-color 0.15s;

  &.is-unread {
    color: #1a293c;
    font-weight: 600;
  }

  &.active {
    color: #1f334d;
    background: #e9f2fc;
    font-weight: 600;
  }

  &:hover {
    background: #edf5fc;

    .history-item-time {
      display: none;
    }
    .history-item-actions {
      display: inline-flex;
    }
  }
}

.history-status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: transparent;

  &.is-running {
    background: #2678f3;
    box-shadow: 0 0 0 3px rgba(38, 120, 243, 0.18);
    animation: history-pulse 1.5s infinite;
  }
  &.is-waiting {
    background: #ef6c00;
    box-shadow: 0 0 0 3px rgba(239, 108, 0, 0.16);
  }
  &.is-unread {
    background: #1ea85a;
    box-shadow: 0 0 0 3px rgba(30, 168, 90, 0.18);
  }
  &.is-idle {
    width: 0;
    margin-right: -4px;
  }
}

@keyframes history-pulse {
  0%, 100% {
    opacity: 1;
  }
  50% {
    opacity: 0.4;
  }
}

.history-item-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.history-item-time {
  font-size: 11px;
  color: #9aa9bc;
  font-weight: 400;
  white-space: nowrap;
  flex-shrink: 0;
}

.history-item-actions {
  display: none;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}

.history-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: #5c708a;
  cursor: pointer;

  &:hover {
    background: #dce9fa;
    color: #1d6fe2;
  }
}
</style>
