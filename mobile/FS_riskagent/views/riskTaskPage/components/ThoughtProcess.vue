<template>
  <div v-if="events.length > 0" class="thought-process-wrap">
    <!-- running 状态：默认展示思考过程流，支持点击收起/展开 -->
    <template v-if="task.status === 'running'">
      <div class="thought-toggle" @click="$emit('toggle', `running-${messageId}`)">
        <span>模型思考过程 ({{ events.length }})</span>
        <van-icon
          :name="expanded ? 'arrow-up' : 'arrow-down'"
          class="thought-toggle-icon"
        />
      </div>
      <div class="thought-steps-scroll" :class="{ 'is-expanded': expanded }">
        <el-steps direction="vertical" :active="0" class="thought-steps">
          <el-step
            v-for="item in events"
            :key="item.id"
            status="process"
            class="thought-step"
          >
            <template #description>
              <div class="cot-item">
                <div class="cot-meta">
                  <span class="cot-tag" :class="{ 'is-think': item.isThinking }">
                    {{ item.isThinking ? '推理' : '说明' }}
                  </span>
                  <span v-if="item.time" class="cot-time">{{ item.time }}</span>
                </div>
                <MarkdownContent :content="item.text" class="step-summary" />
              </div>
            </template>
          </el-step>
        </el-steps>
      </div>
    </template>

    <!-- 非 running 状态：默认收起，点击展开/收起 -->
    <template v-else>
      <div class="thought-toggle" @click="$emit('toggle', messageId)">
        <span>完整思考过程 ({{ events.length }})</span>
        <van-icon
          :name="expanded ? 'arrow-up' : 'arrow-down'"
          class="thought-toggle-icon"
        />
      </div>
      <el-steps
        v-show="expanded"
        direction="vertical"
        :active="0"
        class="thought-steps"
      >
        <el-step
          v-for="item in events"
          :key="item.id"
          status="success"
          class="thought-step"
        >
          <template #description>
            <div class="cot-item">
              <div class="cot-meta">
                <span class="cot-tag" :class="{ 'is-think': item.isThinking }">
                  {{ item.isThinking ? '推理' : '说明' }}
                </span>
                <span v-if="item.time" class="cot-time">{{ item.time }}</span>
              </div>
              <MarkdownContent :content="item.text" class="step-summary" />
            </div>
          </template>
        </el-step>
      </el-steps>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue';
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import { useTaskDisplay } from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskDisplay';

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
});

defineEmits(['toggle']);

const { processTaskEvents } = useTaskDisplay();
const events = computed(() =>
  processTaskEvents(props.task?.events, props.task?.outputText)
);
</script>

<style scoped lang="scss">
.thought-process-wrap {
  margin-top: 20px;

  .thought-toggle {
    display: flex;
    align-items: center;
    justify-content: flex-start;
    margin-bottom: 16px;
    gap: 8px;
    font-family: PingFangSC-Medium;
    font-size: 26px;
    font-weight: 500;
    color: #5b6d85;
    cursor: pointer;
    user-select: none;

    .thought-toggle-icon {
      font-size: 26px;
      color: #8c99ab;
    }
  }

  .thought-steps-scroll {
    overflow-y: visible;
    &::-webkit-scrollbar {
      display: none;
    }
    scrollbar-width: none;
    -ms-overflow-style: none;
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
