<template>
  <!-- 顶部紧凑任务状态汇总条（仅存在后台/历史子任务时显示，不占用纯聊天空间） -->
  <div
    v-if="tasks.length > 0"
    class="task-status-bar"
    @click="$emit('click')"
  >
    <div class="status-bar-pills">
      <span v-if="boardCounts.running" class="bar-pill is-running">
        运行中 {{ boardCounts.running }}
      </span>
      <span v-if="boardCounts.queued" class="bar-pill is-queued">
        排队 {{ boardCounts.queued }}
      </span>
      <span v-if="boardCounts.waitingHuman" class="bar-pill is-waiting">
        待确认 {{ boardCounts.waitingHuman }}
      </span>
      <span v-if="boardCounts.succeeded" class="bar-pill is-done">
        已完成 {{ boardCounts.succeeded }}
      </span>
      <span v-if="boardCounts.failed" class="bar-pill is-failed">
        失败 {{ boardCounts.failed }}
      </span>
      <span
        v-if="
          !boardCounts.running &&
          !boardCounts.queued &&
          !boardCounts.waitingHuman &&
          !boardCounts.succeeded &&
          !boardCounts.failed
        "
        class="bar-pill is-neutral"
      >
        共 {{ tasks.length }} 个子任务
      </span>
    </div>
    <div class="status-bar-entry">
      <span>工作台 ({{ tasks.length }})</span>
      <van-icon name="arrow" />
    </div>
  </div>
</template>

<script setup>
defineProps({
  // 子任务列表
  tasks: { type: Array, default: () => [] },
  // 各状态计数
  boardCounts: { type: Object, default: () => ({}) },
});

defineEmits(['click']);
</script>

<style scoped lang="scss">
.task-status-bar {
  flex-shrink: 0;
  margin: 8px 24px 0;
  padding: 16px 20px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.86);
  border: 1px solid rgba(214, 228, 250, 0.9);
  box-shadow: 0 4px 12px rgba(42, 122, 255, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;

  .status-bar-pills {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
    min-width: 0;
  }

  .bar-pill {
    font-size: 22px;
    font-weight: 600;
    padding: 4px 12px;
    border-radius: 999px;
    white-space: nowrap;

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
    &.is-done {
      background: #eaf8f0;
      color: #1a8a4b;
    }
    &.is-failed {
      background: #fff0f0;
      color: #cf2a2a;
    }
    &.is-neutral {
      background: #f2f4f7;
      color: #5b6d85;
    }
  }

  .status-bar-entry {
    flex-shrink: 0;
    display: inline-flex;
    align-items: center;
    gap: 4px;
    font-size: 24px;
    font-weight: 600;
    color: #2a7aff;
  }
}
</style>
