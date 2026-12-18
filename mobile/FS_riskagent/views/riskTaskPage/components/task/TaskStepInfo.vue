<template>
  <div class="step-info">
    <!-- stageList 为空时展示占位提示 -->
    <div v-if="!stageList.length" class="step-empty">暂无阶段进展</div>
    <el-steps
      v-else
      direction="vertical"
      :active="activeStepIndex(task)"
    >
      <el-step
        v-for="(stage, idx) in stageList"
        :key="stage.code || idx"
        :status="stepStatus(stage.status)"
        :class="`step-status--${stage.status}`"
      >
        <template #title>
          <div class="step-header">
            <span class="step-name"
              >{{ idx < 9 ? "0" + (idx + 1) : idx + 1 }} ·
              {{ stage.name }}</span
            >
            <span class="step-status" :class="stage.status">
              <van-loading
                v-if="stage.status === 'running'"
                size="12px"
                color="#1d6fe2"
                class="step-status-loading"
              />
              <span>{{ statusText(stage.status) }}</span>
            </span>
          </div>
        </template>
        <template #description>
          <div v-if="stage.summary" class="step-summary">
            <MarkdownContent :options="{ html: true }" :content="getSummaryContent(stage.summary)" />
          </div>
          <div v-else-if="stage.status === 'running'" class="step-summary is-pending">
            正在执行本阶段分析…
          </div>
        </template>
      </el-step>
    </el-steps>
    <!-- 全部完成且最后阶段有 uid 时，提示用户去排查名单查看 -->
    <div v-if="isAnalysisCompleted(task)" class="completion-tip" @click="$emit('viewScreening')">
      <span>查看排查名单</span>
      <van-icon name="arrow" class="completion-tip-icon" />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue';
import MarkdownContent from "@/pages/FS_riskagent/component/Common/MarkdownContent.vue";
import { buildTaskStages, useTaskDisplay } from "@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay";

const props = defineProps({
  // 当前任务的 task 对象
  task: {
    type: Object,
    required: true,
  },
  stageNameMap: {
    type: Object,
    default: () => ({}),
  },
});

defineEmits(['viewScreening']);

const { statusText, stepStatus, activeStepIndex, isAnalysisCompleted } = useTaskDisplay();

const stageList = computed(() => buildTaskStages(props.task, props.stageNameMap));

const getSummaryContent = (summary) => `<span style='color: #666'>摘要：</span>${summary}`;
</script>

<style scoped lang="scss">
.step-info {
  background: rgba(255, 255, 255, 0.85);
  border-radius: 0px 0px 16px 16px;
  border: 1px solid rgba(235, 235, 235, 1);
  padding: 24px;

  // el-steps 样式覆盖
  :deep(.el-steps) {
    // 阶段间距
    .el-step {
      padding-bottom: 0;
      &:last-child {
        padding-bottom: 0;
        .el-step__line {
          display: none;
        }
      }
    }

    // 圆点节点：统一 20px 实心圆，隐藏数字，按实际 status 配色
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

    // 按实际 status 精确配色圆点
    .step-status--succeeded .el-step__icon,
    .step-status--completed .el-step__icon,
    .step-status--success .el-step__icon {
      background: #52c41a;
    }

    .step-status--running .el-step__icon {
      background: #5491ff;
    }

    .step-status--failed .el-step__icon,
    .step-status--interrupted .el-step__icon {
      background: #ff6868;
    }

    .step-status--waiting_human .el-step__icon {
      background: #374151;
    }

    .step-status--queued .el-step__icon {
      background: #fa8c16;
    }

    .step-status--pending .el-step__icon,
    .step-status--stopped .el-step__icon,
    .step-status--cancelled .el-step__icon {
      background: #d8dde3;
    }

    // 连接线：默认灰色虚线，强制覆盖所有状态的默认色
    .el-step__line {
      width: 0;
      left: 9px !important;
      top: 20px !important;
      border-left: 2px dashed #d8dde3 !important;
      border-color: #d8dde3 !important;
      background-color: transparent !important;
    }
    // 隐藏 el-step__line-inner 绿色实线
    .el-step__line-inner {
      display: none !important;
    }

    // 标题区
    .el-step__title {
      line-height: 32px;
    }
    .el-step__description {
      padding-top: 4px;
    }
  }

  // 自定义内容样式
  .step-header {
    display: flex;
    align-items: center;
    justify-content: space-between;

    .step-name {
      font-family: PingFangSC-Semibold;
      font-size: 26px;
      color: #333333;
      font-weight: 600;
      line-height: 30px;
    }

    .step-status {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-family: PingFangSC-Regular;
      font-size: 24px;
      padding: 2px 12px;
      border-radius: 6px;
      line-height: 28px;
      white-space: nowrap;

      .step-status-loading {
        display: inline-flex;
      }

      // 已完成类（succeeded / completed / success）：绿色
      &.succeeded,
      &.completed,
      &.success {
        color: #1b8c4e;
      }
      // 分析中（running）：蓝色
      &.running {
        color: #1d6fe2;
      }
      // 待确认（waiting_human）：深灰
      &.waiting_human {
        color: #374151;
      }
      // 执行失败（failed）/ 已中断（interrupted）：红色
      &.failed,
      &.interrupted {
        color: #ff6868;
      }
      // 排队中（queued）：橙色
      &.queued {
        color: #d46b08;
      }
      // 等待执行（pending）/ 已暂停（stopped）/ 已取消（cancelled）：浅灰
      &.pending,
      &.stopped,
      &.cancelled {
        color: #84948e;
      }
    }
  }

  .step-summary {
    padding-bottom: 40px;
    font-family: PingFangSC-Regular;
    font-size: 26px;
    color: #999999;
    line-height: 32px;
    word-break: break-all;

    :deep(.markdown-content) {
      display: inline;
      font-size: 26px;
      color: #999;
      line-height: 32px;
      p:first-child {
        display: inline;
      }
    }
  }

  // stageList 为空时的占位提示
  .step-empty {
    text-align: center;
    font-family: PingFangSC-Regular;
    font-size: 26px;
    color: #999999;
    padding: 20px 0;
  }

  // 最后一个 el-step 的 step-summary 去掉底部间距
  .el-step:last-child .step-summary {
    padding-bottom: 0;
  }
}

.completion-tip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 16px;
  padding: 8px 16px;
  background: #52c41a;
  border-radius: 20px;
  font-family: PingFangSC-Regular;
  font-size: 24px;
  color: #ffffff;
  line-height: 28px;
  cursor: pointer;
  user-select: none;
  transition: opacity 0.2s ease;

  &:active {
    opacity: 0.8;
  }

  .completion-tip-icon {
    font-size: 20px;
    color: #ffffff;
  }
}
</style>
