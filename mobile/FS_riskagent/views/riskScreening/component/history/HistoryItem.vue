<template>
  <div class="content-item" @click="$emit('click', item)">
    <div class="item-top-row">
      <div class="item-title-wrap">
        <!-- 未读任务完成红点 -->
        <span
          v-if="showUnreadDot"
          class="unread-dot"
          title="有未读任务结果"
        />
        <span class="item-title">{{ item.title || '未命名对话' }}</span>
      </div>
      <div class="item-actions" @click.stop>
        <button
          type="button"
          class="item-action-btn"
          @click="$emit('rename', item)"
        >
          重命名
        </button>
        <button
          v-if="isArchived"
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
        <span
          v-if="totalRunningCount > 0"
          class="task-badge is-running"
          :title="runningBadgeTitle"
        >
          运行 {{ totalRunningCount }}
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
</template>

<script setup>
import { computed } from 'vue';
import { useUnreadStatus } from "@/pages/FS_riskagent/composables/riskScreening/history/useUnreadStatus";

const props = defineProps({
  item: { type: Object, required: true },
  activeTab: { type: String, default: 'active' },
});

defineEmits(['click', 'rename', 'archive', 'unarchive']);

const { hasUnread } = useUnreadStatus();

// 判断当前项是否处于已归档状态
const isArchived = computed(
  () => props.activeTab === 'archived' || props.item.archived
);

// 未读红点判定
const showUnreadDot = computed(() => hasUnread(props.item));

// 合并 waiting_async_job_count 到「运行」角标，与 PC 历史侧边栏口径一致
const totalRunningCount = computed(
  () => (props.item?.runningTaskCount || 0) + (props.item?.waiting_async_job_count || 0)
);

const runningBadgeTitle = computed(() => {
  const asyncCount = props.item?.waiting_async_job_count || 0;
  if (asyncCount > 0) {
    return `运行中 ${totalRunningCount.value}（含后台处理 ${asyncCount}）`;
  }
  return `运行中 ${totalRunningCount.value}`;
});
</script>

<style scoped lang="scss">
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
</style>
