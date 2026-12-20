<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import TaskBoardCard from './TaskBoardCard.vue'
import {
  buildTaskBoardTabs,
  filterBoardTasks,
  sortBoardTasks
} from '@/composables/sessions/sessionTaskUtils'

const props = defineProps({
  tasks: { type: Array, default: () => [] },
  activeTaskId: { type: String, default: '' },
  filter: { type: String, default: 'all' },
  expanded: { type: Boolean, default: false },
  taskMetaMap: { type: Object, default: () => ({}) },
  workspaceFiles: { type: Array, default: () => [] },
  retryingTaskId: { type: String, default: '' },
  toolNameMap: { type: Object, default: () => ({}) },
  stageNameMap: { type: Object, default: () => ({}) }
})

const emit = defineEmits([
  'update:filter',
  'select-task',
  'focus-detail',
  'cancel-task',
  'retry-task',
  'focus-review',
  'send-mail',
  'toggle-expand'
])

const sortMode = ref('priority')
const boardContainerRef = ref(null)
const containerWidth = ref(0)
let resizeObserver = null

const tabs = computed(() => buildTaskBoardTabs(props.tasks))

const activeSubHint = computed(() => {
  const activeTab = tabs.value.find((tab) => tab.key === 'active')
  if (!activeTab) {
    return ''
  }
  const parts = []
  if (activeTab.waitingAsyncJob > 0) {
    parts.push(`名单排查 ${activeTab.waitingAsyncJob}`)
  }
  if (activeTab.queued > 0) {
    parts.push(`排队 ${activeTab.queued}`)
  }
  return parts.length ? `含 ${parts.join(' / ')}` : ''
})

const displayedTasks = computed(() => {
  const filtered = filterBoardTasks(props.tasks, props.filter)
  return sortBoardTasks(filtered, sortMode.value)
})

const gridColumnClass = computed(() => {
  if (containerWidth.value >= 1040) {
    return 'is-cols-3'
  }
  if (containerWidth.value >= 640) {
    return 'is-cols-2'
  }
  return 'is-cols-1'
})

const hasManyTasksHint = computed(() => props.tasks.length >= 3 && !props.expanded)

function toggleSortMode() {
  sortMode.value = sortMode.value === 'priority' ? 'dispatch' : 'priority'
}

onMounted(() => {
  const el = boardContainerRef.value
  if (!el || typeof ResizeObserver === 'undefined') {
    return
  }
  containerWidth.value = el.getBoundingClientRect().width
  resizeObserver = new ResizeObserver((entries) => {
    const entry = entries[0]
    if (entry) {
      containerWidth.value = entry.contentRect.width
    }
  })
  resizeObserver.observe(el)
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
})
</script>

<template>
  <section ref="boardContainerRef" class="tb-view" aria-label="任务看板">
    <div class="tb-toolbar">
      <div class="tb-tabs" role="tablist" aria-label="任务状态筛选">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="filter === tab.key"
          class="tb-tab"
          :class="[`tab-${tab.key}`, { active: filter === tab.key }]"
          :title="tab.key === 'active' && activeSubHint ? activeSubHint : tab.label"
          @click="emit('update:filter', tab.key)"
        >
          <span v-if="tab.alert" class="tb-alert-dot" aria-hidden="true" />
          <span>{{ tab.label }}</span>
          <span class="tb-tab-count">{{ tab.count }}</span>
        </button>
      </div>

      <div class="tb-toolbar-right">
        <button
          type="button"
          class="tb-tool-btn"
          :title="sortMode === 'priority' ? '当前按状态优先级排序，点击切换为派发顺序' : '当前按派发顺序排序，点击切换为状态优先级'"
          @click="toggleSortMode"
        >
          {{ sortMode === 'priority' ? '优先级' : '派发顺序' }}
        </button>
        <button
          v-if="tasks.length >= 2"
          type="button"
          class="tb-tool-btn tb-expand-btn"
          :class="{ 'is-expanded': expanded, 'has-many': hasManyTasksHint }"
          :title="expanded ? '还原看板区域为约 1/3 高度' : '放大任务列表区域方便切换多任务'"
          :aria-pressed="expanded"
          @click="emit('toggle-expand')"
        >
          <svg
            v-if="expanded"
            class="tb-expand-icon"
            viewBox="0 0 14 14"
            fill="none"
            aria-hidden="true"
          >
            <path d="M5 1.5V4.5H2M9 1.5V4.5H12M5 12.5V9.5H2M9 12.5V9.5H12" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
          <svg
            v-else
            class="tb-expand-icon"
            viewBox="0 0 14 14"
            fill="none"
            aria-hidden="true"
          >
            <path d="M2 5V2H5M12 5V2H9M2 9V12H5M12 9V12H9" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
          <span>{{ expanded ? '还原' : '放大列表' }}</span>
        </button>
      </div>
    </div>

    <div v-if="filter === 'active' && activeSubHint" class="tb-sub-hint">
      进行中任务{{ activeSubHint }}
    </div>

    <div class="tb-scroll">
      <div v-if="!displayedTasks.length" class="tb-empty">
        {{ filter === 'all' ? '当前对话暂无分析子任务' : '当前筛选条件下暂无任务' }}
      </div>

      <div v-else class="tb-grid" :class="gridColumnClass">
        <TaskBoardCard
          v-for="item in displayedTasks"
          :key="item.id"
          :task="item"
          :meta="taskMetaMap[item.id] || {}"
          :workspace-files="workspaceFiles"
          :active="item.id === activeTaskId"
          :expanded="expanded"
          :retrying="retryingTaskId === item.id"
          :tool-name-map="toolNameMap"
          :stage-name-map="stageNameMap"
          @select="emit('select-task', $event)"
          @focus-detail="emit('focus-detail', $event)"
          @cancel="emit('cancel-task', $event)"
          @retry="emit('retry-task', $event)"
          @focus-review="emit('focus-review', $event)"
          @send-mail="emit('send-mail', $event)"
        />
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.tb-view {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #f7f9fc;
}

.tb-toolbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px;
  padding: 7px 12px;
  background: #fafcff;
  border-bottom: 1px solid #edf2f8;
}

.tb-tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  overflow-x: auto;
  min-width: 0;
  scrollbar-width: none;

  &::-webkit-scrollbar {
    display: none;
  }
}

.tb-tab {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid #e2eaf5;
  background: #ffffff;
  color: #4c6280;
  font-size: 11.5px;
  line-height: 1.5;
  white-space: nowrap;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.15s ease;

  &:hover {
    border-color: #bfd6ff;
    color: #1b6bef;
  }

  &.active {
    background: #edf4ff;
    border-color: #3b7eff;
    color: #1961d4;
    font-weight: 600;
  }

  &.tab-waiting_human {
    border-color: #ffd8b5;
    color: #c24e10;
    background: #fff6ee;

    &.active {
      background: #ffebd9;
      border-color: #ef6c00;
    }
  }
}

.tb-alert-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #ef6c00;
  animation: tbAlertPulse 1.4s ease-in-out infinite;
}

@keyframes tbAlertPulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.35; }
}

.tb-tab-count {
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
  opacity: 0.85;
}

.tb-toolbar-right {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.tb-tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  border: 1px solid #dce5f2;
  background: #ffffff;
  color: #4c6280;
  font-size: 11px;
  line-height: 1.3;
  padding: 3px 7px;
  border-radius: 6px;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.15s ease;

  &:hover {
    border-color: #3b7eff;
    color: #1b6bef;
  }
}

.tb-expand-btn {
  &.has-many {
    border-color: #bdd4fb;
    background: #f2f7ff;
    color: #1d62cf;
  }

  &.is-expanded {
    border-color: #3b7eff;
    background: #edf4ff;
    color: #1961d4;
    font-weight: 500;
  }
}

.tb-expand-icon {
  width: 11px;
  height: 11px;
  flex-shrink: 0;
}

.tb-sub-hint {
  flex-shrink: 0;
  padding: 4px 12px 0;
  font-size: 11px;
  color: #5b708b;
}

.tb-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px 12px;
  scrollbar-width: thin;
  scrollbar-color: #dce5ef transparent;
}

.tb-empty {
  padding: 24px 12px;
  text-align: center;
  font-size: 12.5px;
  color: #8293aa;
}

.tb-grid {
  display: grid;
  gap: 7px;
  align-items: start;

  &.is-cols-1 {
    grid-template-columns: minmax(0, 1fr);
  }
  &.is-cols-2 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  &.is-cols-3 {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
