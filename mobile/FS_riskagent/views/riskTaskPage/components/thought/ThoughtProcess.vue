<template>
  <div v-if="events.length > 0 || task.status === 'running'" class="thought-process-wrap">
    <div class="thought-toggle" @click="handleToggle">
      <div class="thought-toggle-left">
        <span class="thought-toggle-title">
          {{ task.status === 'running' ? '模型思考过程' : '完整思考过程' }}
        </span>
        <span class="thought-count-pill">{{ events.length }}</span>
        <span v-if="cotLiveStatusText" class="thought-live-pill">
          <van-loading size="12px" color="#1d6fe2" />
          <span class="thought-live-text">{{ cotLiveStatusText }}</span>
        </span>
      </div>
      <div class="thought-toggle-right">
        <span>{{ isOpen ? '收起' : '展开' }}</span>
        <van-icon
          :name="isOpen ? 'arrow-up' : 'arrow-down'"
          class="thought-toggle-icon"
        />
      </div>
    </div>

    <div
      v-show="isOpen"
      ref="scrollRef"
      class="thought-steps-scroll"
      @scroll="onScroll"
    >
      <div v-if="!events.length && task.status === 'running'" class="thought-empty">
        <van-loading size="14px" color="#1d6fe2" />
        <span>模型正在思考分析中，等待输出推理过程…</span>
      </div>
      <el-steps v-else direction="vertical" :active="0" class="thought-steps">
        <el-step
          v-for="item in events"
          :key="item.id"
          :status="task.status === 'running' ? 'process' : 'success'"
          class="thought-step"
        >
          <template #description>
            <div class="cot-item">
              <div class="cot-meta">
                <span class="cot-tag" :class="{ 'is-think': item.isThinking }">
                  {{ item.isThinking ? '推理' : '说明' }}
                </span>
                <span v-if="item.shortTime" class="cot-time">{{ item.shortTime }}</span>
              </div>
              <MarkdownContent :content="item.text" class="step-summary" />
            </div>
          </template>
        </el-step>
      </el-steps>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue';
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import {
  formatShortTime,
  getCotLiveStatusText,
  isNearBottom,
  useTaskDisplay,
} from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';

const props = defineProps({
  task: {
    type: Object,
    required: true,
  },
  messageId: {
    type: [String, Number],
    required: true,
  },
  expanded: {
    type: Boolean,
    default: false,
  },
  // 是否允许运行中自动展开（默认 false：模型思考过程默认收起，需点击触发打开）
  autoExpandRunning: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits(['toggle']);

const { processTaskEvents } = useTaskDisplay();
const scrollRef = ref(null);
const pinnedToBottom = ref(true);
const userToggled = ref(false);
const localExpanded = ref(false);

const events = computed(() =>
  processTaskEvents(props.task?.events, props.task?.outputText).map((item) => ({
    ...item,
    shortTime: formatShortTime(item.time),
  }))
);

const cotLiveStatusText = computed(() =>
  getCotLiveStatusText(props.task, events.value)
);

const isOpen = computed(() => {
  if (userToggled.value) {
    return localExpanded.value;
  }
  if (props.autoExpandRunning && props.task?.status === 'running') {
    return true;
  }
  return props.expanded;
});

async function scrollToBottom() {
  await nextTick();
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight;
  }
}

function onScroll() {
  pinnedToBottom.value = isNearBottom(scrollRef.value);
}

function handleToggle() {
  const next = !isOpen.value;
  userToggled.value = true;
  localExpanded.value = next;
  emit('toggle', props.messageId);
  if (next) {
    pinnedToBottom.value = true;
    scrollToBottom();
  }
}

watch(
  () => props.messageId,
  () => {
    userToggled.value = false;
    localExpanded.value = false;
    pinnedToBottom.value = true;
    if (isOpen.value) {
      scrollToBottom();
    }
  }
);

const scrollSignature = computed(() => {
  const list = events.value;
  const last = list[list.length - 1];
  return `${list.length}:${last?.text?.length || 0}`;
});

watch(scrollSignature, async () => {
  if (isOpen.value && props.task?.status === 'running' && pinnedToBottom.value) {
    await scrollToBottom();
  }
});
</script>

<style scoped lang="scss">
.thought-process-wrap {
  margin-top: 20px;
  padding: 20px 22px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid #e6edf7;
  border-radius: 16px;

  .thought-toggle {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    font-family: PingFangSC-Medium;
    font-size: 26px;
    font-weight: 500;
    color: #2c3e55;
    cursor: pointer;
    user-select: none;
  }

  .thought-toggle-left {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
    flex: 1;
  }

  .thought-toggle-title {
    white-space: nowrap;
    flex-shrink: 0;
    font-weight: 600;
  }

  .thought-count-pill {
    font-size: 20px;
    padding: 0 10px;
    border-radius: 999px;
    background: #f0f4fa;
    color: #516680;
    line-height: 30px;
    flex-shrink: 0;
  }

  .thought-live-pill {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    min-width: 0;
    padding: 2px 12px;
    border-radius: 999px;
    background: #eaf3ff;
    border: 1px solid #cfe2ff;
    color: #1d6fe2;
    font-size: 20px;
    line-height: 28px;
  }

  .thought-live-text {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    min-width: 0;
  }

  .thought-toggle-right {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    flex-shrink: 0;
    font-size: 22px;
    color: #2a7aff;
    white-space: nowrap;

    .thought-toggle-icon {
      font-size: 22px;
      color: #2a7aff;
    }
  }

  .thought-steps-scroll {
    margin-top: 16px;
    max-height: 440px;
    overflow-y: auto;
    overflow-x: hidden;
    &::-webkit-scrollbar {
      display: none;
    }
    scrollbar-width: none;
    -ms-overflow-style: none;
  }

  .thought-empty {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    padding: 24px 12px;
    font-size: 23px;
    color: #7c8ea6;
  }

  :deep(.thought-steps) {
    margin-top: 12px;

    .el-step {
      padding-bottom: 0;
      &:last-child {
        padding-bottom: 0;
        .el-step__line {
          display: none;
        }
      }
    }

    .el-step__head {
      width: 20px;
      .el-step__icon {
        width: 20px;
        height: 20px;
        border-width: 0;
        font-size: 0;
      }
      .el-step__icon-inner {
        display: none;
      }
    }

    .thought-step .el-step__icon {
      background: #c7d4e6;
    }

    .el-step__line {
      width: 0;
      left: 9px !important;
      top: 20px !important;
      border-left: 2px dashed #d8dde3 !important;
      border-color: #d8dde3 !important;
      background-color: transparent !important;
    }
    .el-step__line-inner {
      display: none !important;
    }

    .el-step__title {
      line-height: 28px;
    }
    .el-step__description {
      padding-top: 0;
    }
  }

  .cot-item {
    margin-top: -28px;
    padding-bottom: 24px;
  }

  .cot-meta {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 8px;

    .cot-tag {
      padding: 2px 10px;
      border-radius: 6px;
      font-size: 20px;
      background: #eef4ff;
      color: #2a7aff;

      &.is-think {
        background: #f3ecff;
        color: #6b46c1;
      }
    }

    .cot-time {
      font-size: 20px;
      color: #99a6b8;
    }
  }

  .step-summary {
    font-family: PingFangSC-Regular;
    font-size: 24px;
    color: #5b6d85;
    line-height: 34px;
    word-break: break-all;
  }
}
</style>
