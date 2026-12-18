<template>
  <div class="progress-info" :class="{ 'is-sticky': sticky }">
    <!-- 第一部分：阶段进展标题 -->
    <div class="progress-title">
      <img :src="stepSvg" class="progress-title-icon" />
      <span>阶段进展</span>
      <!-- 任务运行中时展示正在分析中的提示与 loading 动画 -->
      <template v-if="task.status === 'running'">
        <div class="analyzing-wrap">
          <van-loading size="16px" color="#52c41a" />
          <span class="analyzing-tip">
            <span v-if="analyzingTipIndex === 0">正在分析中·{{ stageNameMap[task.currentStage] || stageLabel(task.currentStage) }}</span>
            <span v-else>预计用时5-8分钟</span>
          </span>
        </div>
      </template>
      <!-- 非运行状态展示当前状态中文文案，颜色随状态变化 -->
      <template v-else>
        <div class="analyzing-wrap">
          <span class="analyzing-tip task-status-text" :class="`task-status--${task.status}`">
            {{ statusText(task.status) }}
          </span>
        </div>
      </template>
    </div>
    <!-- 第二部分：五段进度条 -->
    <!-- 任务运行中时默认显示五段灰色进度条，进度跑完后动态渲染已完成阶段 -->
    <div class="progress-bar">
      <div
        v-for="(stage, idx) in (task.status === 'running' ? runningStages : progressStages(task))"
        :key="idx"
        class="progress-bar-segment"
        :class="{ 'is-done': stage.done }"
      ></div>
    </div>
    <!-- 第三部分：左右两栏统计 -->
    <div class="progress-summary">
      <div class="progress-summary-left">
        已完成 {{ completedStageCount(task) }} 个阶段
      </div>
      <div class="progress-summary-right">
        已用时 {{ formatDuration(task) }}
      </div>
    </div>
  </div>
</template>

<script setup>
import stepSvg from '@/pages/FS_riskagent/assets/step.svg';
import { useTaskDisplay } from "@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay";

const { stageLabel, statusText, completedStageCount, progressStages, formatDuration } = useTaskDisplay();

import { computed } from 'vue';

const props = defineProps({
  // 当前任务的 task 对象
  task: {
    type: Object,
    required: true,
  },
  // 阶段名称字典（stageNameMap），来自 useDictData
  stageNameMap: {
    type: Object,
    default: () => ({}),
  },
  // 分析提示轮播索引，来自 useAnalyzingTip
  analyzingTipIndex: {
    type: Number,
    default: 0,
  },
  // 是否吸顶（抽屉内默认不吸顶，避免遮挡阶段列表）
  sticky: {
    type: Boolean,
    default: false,
  },
});

// 任务运行中时固定展示五段进度条，已完成的阶段显示蓝色，其余灰色
const runningStages = computed(() => {
  const doneCount = completedStageCount(props.task);
  return Array.from({ length: 5 }, (_, idx) => ({ done: idx < doneCount }));
});
</script>

<style scoped lang="scss">
.progress-info {
  &.is-sticky {
    position: sticky;
    top: 0;
    z-index: 10;
  }
  background-color: #e7e8ff;
  background-image: linear-gradient(
    104deg,
    rgba(229, 244, 255, 1) 0%,
    rgba(231, 232, 255, 1) 100%
  );
  border-radius: 16px 16px 0px 0px;
  padding: 24px;

  // 第一部分：标题
  .progress-title {
    display: flex;
    align-items: center;
    font-family: PingFangSC-Semibold;
    font-size: 26px;
    color: #1f2b44;
    font-weight: 600;
    line-height: 32px;
    margin-bottom: 16px;

    .progress-title-icon {
      width: 40px;
      height: 40px;
      margin-right: 8px;
    }

    .analyzing-wrap {
      display: flex;
      align-items: center;
      margin-left: auto;
    }

    .analyzing-tip {
      margin-left: 8px;
      font-size: 26px;
      font-weight: 400;
      color: #52c41a;
    }

    // 非运行状态文案：根据状态展示不同颜色
    .task-status-text {
      margin-left: 0;
    }
    .task-status--succeeded,
    .task-status--completed,
    .task-status--success {
      color: #52c41a;
    }
    .task-status--failed {
      color: #f5222d;
    }
    .task-status--interrupted {
      color: #faad14;
    }
    .task-status--waiting_human {
      color: #cf5614;
    }
    .task-status--queued {
      color: #d46b08;
    }
    .task-status--pending,
    .task-status--stopped,
    .task-status--cancelled {
      color: #999999;
    }
  }

  // 第二部分：五段进度条
  .progress-bar {
    display: flex;
    gap: 8px;
    margin-bottom: 16px;
    .progress-bar-segment {
      flex: 1;
      height: 8px;
      border-radius: 4px;
      background: #d8dde3; // 未执行：灰色
      &.is-done {
        background-image: linear-gradient(
          268deg,
          #2a7aff 0%,
          #00aff2 100%
        );
      }
    }
  }

  // 第三部分：左右两栏统计
  .progress-summary {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-family: PingFangSC-Regular;
    font-size: 24px;
    color: #445c86;
    line-height: 28px;
    .progress-summary-left {
      text-align: left;
    }
    .progress-summary-right {
      text-align: right;
    }
  }
}
</style>
