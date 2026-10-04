import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
export const useSessionStore = defineStore('sessions', () => {
  const items = ref([])
  const selectedId = ref(null)
  const selected = computed(() => items.value.find((item) => item.id === selectedId.value) ?? null)
  function replace(next) {
    items.value = next
    if (selectedId.value && !next.some((item) => item.id === selectedId.value))
      selectedId.value = null
  }
  function upsert(item) {
    const index = items.value.findIndex((value) => value.id === item.id)
    if (index < 0)
      items.value = [item, ...items.value]
    else
      items.value.splice(index, 1, item)
  }
  return { items, selectedId, selected, replace, upsert }
})
