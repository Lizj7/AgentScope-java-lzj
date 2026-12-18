<template>
  <div class="tab-btn-list">
    <div
      v-for="tab in tabList"
      :key="tab.value"
      class="tab-btn"
      :class="{ active: activeTab === tab.value }"
      @click="$emit('tab-change', tab.value)"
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
</template>

<script setup>
const props = defineProps({
  activeTab: { type: String, default: 'active' },
  unreadCount: { type: Number, default: 0 },
});

const tabList = [
  { label: '全部对话', value: 'active' },
  { label: '已归档', value: 'archived' },
];

defineEmits(['tab-change']);
</script>

<style scoped lang="scss">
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
</style>
