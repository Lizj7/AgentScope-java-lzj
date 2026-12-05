<template>
  <div v-loading="loading" class="hz-table-page">
    <hz-calendar>
      <template #dateCell="{ date, data }">
        <p :class="data.isSelected ? 'is-selected' : ''">
          {{ data.day.split("-").slice(1).join("-") }}
          {{ data.isSelected ? "✔️" : "" }}
        </p>
      </template>
    </hz-calendar>
  </div>
</template>
<script setup>
import { ref } from "vue";
defineOptions({
  name: "HwzCalendar",
});
const loading = ref(false);
</script>

<style scoped lang="scss">
.is-selected {
  color: #1989fa;
}
</style>
