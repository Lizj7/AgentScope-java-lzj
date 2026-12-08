<template>
  <van-popup
    v-model:show="show"
    position="right"
    :style="{ width: '82%', height: '100%' }"
  >
    <div class="right-popup-content">
      <div class="card-title">
        <div class="card-title-top">
          <div class="text">
            <div class="title">对话历史</div>
            <div class="tips">每一次思考，都有迹可循</div>
          </div>
          <div class="avatar">
            <img src="../../../assets/smart-child.svg" alt="avatar" />
          </div>
        </div>
        <van-search
          v-model="keyword"
          placeholder="搜索对话"
          @search="onSearch"
          @clear="onSearch"
        />
      </div>

      <div class="card-body">
        <!-- 全部对话 / 已归档 Tab -->
        <div class="tab-btn-list">
          <div
            v-for="tab in tabList"
            :key="tab.value"
            class="tab-btn"
            :class="{ active: activeTab === tab.value }"
            @click="onTabChange(tab.value)"
          >
            <span>{{ tab.label }}</span>
            <span
              v-if="tab.value === 'active' && unreadCount > 0"
              class="tab-unread-badge"
            >
              {{ unreadCount > 99 ? '99+' : unreadCount }}
            </span>
          </div>
        </div>

        <div class="tab-content">
          <div v-if="loading" class="list-state">
            <van-loading size="20px" color="#2a7aff" />
            <span>加载中...</span>
          </div>
          <div v-else-if="!filteredHistoryList.length" class="list-state">
            {{ activeTab === 'archived' ? '暂无已归档对话' : '暂无历史对话' }}
          </div>
          <div v-else class="content-list">
            <div
              v-for="item in filteredHistoryList"
              :key="item.id"
              class="content-item"
              @click="onItemClick(item)"
            >
              <div class="item-top-row">
                <div class="item-title-wrap">
                  <!-- 未读任务完成红点 -->
                  <span
                    v-if="hasUnread(item)"
                    class="unread-dot"
                    title="有未读任务结果"
                  />
                  <span class="item-title">{{ item.title || '未命名对话' }}</span>
                </div>
                <div class="item-actions" @click.stop>
                  <button
                    type="button"
                    class="item-action-btn"
                    @click="openRenameModal(item)"
                  >
                    重命名
                  </button>
                  <button
                    v-if="activeTab === 'archived' || item.archived"
                    type="button"
                    class="item-action-btn"
                    @click="$emit('unarchive', item)"
                  >
                    还原
                  </button>
                  <button
                    v-else
                    type="button"
                    class="item-action-btn"
                    @click="$emit('archive', item)"
                  >
                    归档
                  </button>
                </div>
              </div>

              <div class="item-meta-row">
                <span class="time">
                  {{ item.updatedAtStr || item.createdAtStr }}
                </span>
                <div class="task-badges">
                  <span v-if="item.runningTaskCount > 0" class="task-badge is-running">
                    运行 {{ item.runningTaskCount }}
                  </span>
                  <span v-if="item.queuedTaskCount > 0" class="task-badge is-queued">
                    排队 {{ item.queuedTaskCount }}
                  </span>
                  <span v-if="item.waitingHumanCount > 0" class="task-badge is-waiting">
                    待确认 {{ item.waitingHumanCount }}
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="bottom-mask">
        <div class="bottom-btns">
          <van-button
            type="primary"
            size="large"
            block
            class="btn"
            @click="onCreateConversation"
          >
            新建对话
          </van-button>
        </div>
      </div>
    </div>

    <!-- 重命名弹层（使用已验证的 van-popup，不依赖 van-dialog） -->
    <van-popup
      v-model:show="renameVisible"
      position="center"
      round
      teleport="body"
      :style="{ width: '82%' }"
    >
      <div class="rename-modal">
        <div class="rename-title">重命名对话</div>
        <input
          v-model="renameInput"
          class="rename-input"
          type="text"
          maxlength="120"
          placeholder="请输入新标题（最多 120 字）"
        />
        <div class="rename-actions">
          <button
            type="button"
            class="rename-btn"
            @click="renameVisible = false"
          >
            取消
          </button>
          <button
            type="button"
            class="rename-btn is-primary"
            :disabled="!renameInput.trim() || renameSaving"
            @click="confirmRename"
          >
            {{ renameSaving ? '保存中...' : '确定' }}
          </button>
        </div>
      </div>
    </van-popup>
  </van-popup>
</template>

<script setup>
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import { useHistoryFilter } from '@/pages/FS_riskagent/composables/riskScreening/useHistoryFilter';
import { useRenameModal } from '@/pages/FS_riskagent/composables/riskScreening/useRenameModal';

const router = useRouter();

const props = defineProps({
  historyList: { type: Array, default: () => [] },
  activeTab: { type: String, default: 'active' },
  loading: { type: Boolean, default: false },
});

const emit = defineEmits(['tab-change', 'search', 'archive', 'unarchive', 'rename']);
const show = defineModel({ type: Boolean, default: false });

const {
  keyword,
  filteredHistoryList,
  tabList,
  hasUnread,
  onSearch,
  onTabChange,
} = useHistoryFilter(props, emit);

const unreadCount = computed(() =>
  (props.historyList || []).filter((item) => hasUnread(item)).length
);

const {
  renameVisible,
  renameInput,
  renameSaving,
  openRenameModal,
  confirmRename,
} = useRenameModal(emit);

const onCreateConversation = () => {
  show.value = false;
};

const onItemClick = (item) => {
  show.value = false;
  router.push({
    path: '/FS_riskagent/riskTaskPage',
    query: { conversation: item.id },
  });
};
</script>

<style scoped lang="scss">
.right-popup-content {
  background: #f9fcff;
  height: 100vh;
  position: relative;
  display: flex;
  flex-direction: column;

  .card-title {
    background: url(/assets/card_title.png) top center no-repeat;
    background-size: cover;
    height: auto;
    padding: 68px 30px 16px;
    flex-shrink: 0;

    .card-title-top {
      display: flex;
      flex-direction: row;
      justify-content: space-between;

      .title {
        font-size: 32px;
        color: #333333;
        line-height: 40px;
        font-weight: 600;
      }

      .tips {
        font-size: 20px;
        color: #666;
        line-height: 28px;
        font-weight: 400;
        padding: 12px 0 26px 0;
      }
    }

    .avatar {
      img {
        width: 98px;
        height: 98px;
        border: 1px solid rgba(255, 255, 255, 1);
        border-radius: 49px;
      }
    }

    .van-search {
      background: transparent;
      padding: 0;
    }
  }

  .card-body {
    padding: 0 30px;
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;

    .tab-btn-list {
      display: flex;
      gap: 16px;
      padding: 12px 0;

      .tab-btn {
        display: inline-flex;
        align-items: center;
        gap: 8px;
        font-size: 24px;
        color: #7c8ea6;
        text-align: center;
        font-weight: 400;
        padding: 10px 28px;
        border-radius: 28px;
        background: transparent;

        &.active {
          background: #d2e3ff;
          color: #1f2d3d;
          font-weight: 600;
        }
      }

      .tab-unread-badge {
        min-width: 28px;
        height: 28px;
        padding: 0 8px;
        border-radius: 999px;
        background: #1ea85a;
        color: #ffffff;
        font-size: 19px;
        font-weight: 600;
        line-height: 28px;
        text-align: center;
      }
    }

    .tab-content {
      display: flex;
      flex-direction: column;
      flex: 1;
      overflow: auto;

      .list-state {
        padding: 80px 20px;
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: 12px;
        font-size: 24px;
        color: #8c99ab;
      }

      .content-list {
        padding-bottom: 140px;
      }

      .content-item {
        border-bottom: 1px solid rgba(235, 235, 235, 1);
        padding: 20px 0;

        .item-top-row {
          display: flex;
          align-items: flex-start;
          justify-content: space-between;
          gap: 12px;
        }

        .item-title-wrap {
          flex: 1;
          min-width: 0;
          display: flex;
          align-items: center;
          gap: 10px;
        }

        .unread-dot {
          width: 14px;
          height: 14px;
          border-radius: 50%;
          background: #ff4d4f;
          flex-shrink: 0;
          box-shadow: 0 0 0 4px rgba(255, 77, 79, 0.16);
        }

        .item-title {
          font-size: 27px;
          color: #1f2d3d;
          line-height: 36px;
          font-weight: 500;
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }

        .item-actions {
          display: flex;
          align-items: center;
          gap: 8px;
          flex-shrink: 0;
        }

        .item-action-btn {
          padding: 4px 12px;
          border-radius: 8px;
          border: 1px solid #dce5f2;
          background: #ffffff;
          color: #5b6d85;
          font-size: 20px;
          line-height: 26px;
        }

        .item-meta-row {
          margin-top: 10px;
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 12px;
          flex-wrap: wrap;
        }

        .time {
          font-size: 22px;
          color: #999;
          line-height: 30px;
        }

        .task-badges {
          display: flex;
          align-items: center;
          gap: 8px;
        }

        .task-badge {
          font-size: 19px;
          font-weight: 600;
          padding: 2px 10px;
          border-radius: 999px;

          &.is-running {
            background: #e8f3ff;
            color: #1d6fe2;
          }
          &.is-queued {
            background: #fff7e6;
            color: #d46b08;
          }
          &.is-waiting {
            background: #fff1e6;
            color: #cf5614;
          }
        }
      }
    }
  }

  .bottom-mask {
    position: absolute;
    bottom: 0;
    left: 0;
    width: 100%;
    height: 124px;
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

.rename-modal {
  padding: 28px;
  background: #ffffff;

  .rename-title {
    font-size: 30px;
    font-weight: 600;
    color: #1f2d3d;
    margin-bottom: 20px;
    text-align: center;
  }

  .rename-input {
    width: 100%;
    box-sizing: border-box;
    padding: 16px 18px;
    border-radius: 12px;
    border: 1px solid #d9e4f5;
    font-size: 26px;
    color: #1f2d3d;
    user-select: text !important;
    -webkit-user-select: text !important;
  }

  .rename-actions {
    margin-top: 24px;
    display: flex;
    gap: 16px;
  }

  .rename-btn {
    flex: 1;
    height: 74px;
    border-radius: 12px;
    border: 1px solid #dce5f2;
    background: #ffffff;
    color: #5b6d85;
    font-size: 26px;

    &.is-primary {
      border-color: #2a7aff;
      background: #2a7aff;
      color: #ffffff;
      font-weight: 600;
    }

    &:disabled {
      opacity: 0.55;
    }
  }
}
</style>
