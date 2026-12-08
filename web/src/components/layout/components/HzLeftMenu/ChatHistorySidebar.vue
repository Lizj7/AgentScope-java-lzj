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
  </aside>
</template>

<script setup>
import { useRoute } from 'vue-router'
import { EditPen, FolderAdd, RefreshLeft } from '@element-plus/icons-vue'
import useAgentStore from '@/stores/base/agent'
import { useChatHistorySidebar } from '@/composables/history/useChatHistorySidebar'
import { useHistoryFormatting } from '@/composables/history/useHistoryFormatting'

const props = defineProps({
  isClose: Boolean
})

const route = useRoute()
const agentStore = useAgentStore()

const {
  loading,
  historyQuery,
  isCollapse,
  conversations,
  historyTab,
  switchTab,
  newConversation,
  open,
  handleRename,
  handleArchive,
  handleUnarchive
} = useChatHistorySidebar({ props, route, agentStore })

const {
  isUnread,
  unreadCount,
  statusDotClass,
  statusDotTitle,
  itemTooltip,
  formatRelativeTime
} = useHistoryFormatting({ route, conversations })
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
  line-height: 1.3;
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
