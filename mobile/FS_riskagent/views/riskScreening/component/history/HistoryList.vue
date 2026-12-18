<template>
  <div class="tab-content">
    <!-- 加载态 -->
    <div v-if="loading" class="list-state">
      <van-loading size="20px" color="#2a7aff" />
      <span>加载中...</span>
    </div>
    <!-- 空态 -->
    <div v-else-if="!list.length" class="list-state">
      {{ activeTab === 'archived' ? '暂无已归档对话' : '暂无历史对话' }}
    </div>
    <!-- 列表 -->
    <div v-else class="content-list">
      <HistoryItem
        v-for="item in list"
        :key="item.id"
        :item="item"
        :activeTab="activeTab"
        @click="$emit('item-click', $event)"
        @rename="$emit('rename', $event)"
        @archive="$emit('archive', $event)"
        @unarchive="$emit('unarchive', $event)"
      />
    </div>
  </div>
</template>

<script setup>
import HistoryItem from './HistoryItem.vue';

const props = defineProps({
  list: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  activeTab: { type: String, default: 'active' },
});

defineEmits(['item-click', 'rename', 'archive', 'unarchive']);
</script>

<style scoped lang="scss">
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
}
</style>
