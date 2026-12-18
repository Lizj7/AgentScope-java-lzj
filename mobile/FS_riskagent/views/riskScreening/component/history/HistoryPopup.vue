<template>
  <!-- 右侧弹出层 -->
  <van-popup
    v-model:show="show"
    position="right"
    :style="{ width: '82%', height: '100%' }"
  >
    <div class="right-popup-content">
      <!-- 历史记录搜索头部 -->
      <HistoryHeader v-model="searchKeyword" @search="handleSearch" />

      <div class="card-body">
        <!-- 历史记录分类 Tab -->
        <HistoryTabs
          :activeTab="historyTab"
          :unreadCount="unreadCount"
          @tab-change="onTabChange"
        />

        <!-- 历史记录列表 -->
        <HistoryList
          :list="filteredHistoryList"
          :loading="historyLoading"
          :activeTab="historyTab"
          @item-click="onItemClick"
          @rename="openRenameModal"
          @archive="handleArchive"
          @unarchive="handleUnarchive"
        />
      </div>

      <!-- 底部新建对话按钮 -->
      <div class="bottom-mask">
        <div class="bottom-btns">
          <!-- 新建对话按钮 -->
          <van-button
            type="primary"
            size="large"
            block
            class="btn"
            @click="onNewChat"
          >
            新建对话
          </van-button>
        </div>
      </div>
    </div>

    <!-- 重命名弹窗 -->
    <RenameModal
      v-model:show="renameVisible"
      v-model:inputValue="renameInput"
      @confirm="onRenameConfirm"
    />
  </van-popup>
</template>

<script setup>
import { ref, computed, watch } from "vue";
import HistoryHeader from "./HistoryHeader.vue";
import HistoryTabs from "./HistoryTabs.vue";
import HistoryList from "./HistoryList.vue";
import RenameModal from "./RenameModal.vue";
import { useHistoryTab } from "@/pages/FS_riskagent/composables/riskScreening/history/useHistoryTab";
import { useSearchKeyword } from "@/pages/FS_riskagent/composables/riskScreening/history/useSearchKeyword";
import { useHistoryList } from "@/pages/FS_riskagent/composables/riskScreening/history/useHistoryList";
import { useHistoryFilter } from "@/pages/FS_riskagent/composables/riskScreening/history/useHistoryFilter";
import { useUnreadStatus } from "@/pages/FS_riskagent/composables/riskScreening/history/useUnreadStatus";
import { useArchiveAction } from "@/pages/FS_riskagent/composables/riskScreening/history/useArchiveAction";
import { useRenameModal } from "@/pages/FS_riskagent/composables/riskScreening/history/useRenameModal";

const show = defineModel({ type: Boolean, default: false });
const emit = defineEmits(['new-chat', 'item-click']);

// Tab 状态与配置
const { historyTab } = useHistoryTab();
// 搜索关键词状态
const { searchKeyword } = useSearchKeyword();
// 历史对话列表加载
const {
  historyList,
  historyLoading,
  loadHistoryList,
} = useHistoryList(historyTab, searchKeyword);
// 客户端过滤
const { filteredHistoryList, applyFilter } = useHistoryFilter(searchKeyword);
// 未读状态判定
const { countUnread } = useUnreadStatus();
// 未读总数（用于 Tab 徽章）
const unreadCount = computed(() => countUnread(historyList.value));
// 搜索：先做客户端过滤，再请求后端刷新列表
const handleSearch = () => {
  applyFilter(historyList.value || []);
  loadHistoryList();
};
// Tab 切换：更新状态并刷新列表
const onTabChange = (tab) => {
  if (tab === historyTab.value) return;
  loadHistoryList(tab, searchKeyword.value);
};
// 归档 / 取消归档操作
const { archive, unarchive } = useArchiveAction();
const handleArchive = async (item) => {
  const success = await archive(item);
  if (success) loadHistoryList();
};
const handleUnarchive = async (item) => {
  const success = await unarchive(item);
  if (success) loadHistoryList();
};
// 重命名操作
const { renameVisible, renameTarget, renameInput, openRenameModal, confirmRename } = useRenameModal();
// 确认重命名
const onRenameConfirm = async () => {
  const success = await confirmRename();
  if (success) loadHistoryList();
};
// 监听 historyList 变化，自动执行客户端过滤
watch(
  () => historyList.value,
  (list) => {
    applyFilter(list || []);
  },
  { immediate: true, deep: true }
);
// 弹窗打开时刷新列表
watch(show, (val) => {
  if (val) loadHistoryList('active', '');
});
// 列表项点击：通知父组件处理跳转
const onItemClick = (item) => {
  emit('item-click', item);
};
// 新建对话
const onNewChat = () => {
  emit('new-chat');
};
</script>

<style scoped lang="scss">
.right-popup-content {
  background: #f9fcff;
  height: 100vh;
  position: relative;
  display: flex;
  flex-direction: column;

  .card-body {
    padding: 0 30px;
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }

  .bottom-mask {
    position: absolute;
    bottom: 0;
    left: 0;
    width: 100%;
    height: 150px;
    background: #ffffff;
    border-top: 1px solid #edf2f8;
    z-index: 1;

    .bottom-btns {
      padding: 16px 30px 0 30px;

      .btn {
        background-image: linear-gradient(
          99deg,
          #7f85f4 0%,
          #0093e8 50%,
          #80d0c7 100%
        ) !important;
        border-radius: 12px;
        border: 0;
      }
    }
  }
}
</style>
