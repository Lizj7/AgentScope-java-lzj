<template>
  <div class="m-steps-area" :style="`width: ${totalWidth}px;`">
    <div class="m-steps">
      <div
        v-for="n in totalSteps"
        :key="n"
        :class="[
          'm-steps-item',
          {
            finished: current > n,
            process: current === n && n !== totalSteps,
            'last-process': current === totalSteps && n === totalSteps,
            'middle-wait': current < n && n !== totalSteps,
            'last-wait': current < n && n === totalSteps,
          },
        ]"
      >
        <div
          class="m-info-wrap"
          :style="{ cursor: allowJump ? 'pointer' : 'default' }"
          @click="onChange(n)"
        >
          <div class="m-steps-icon">
            <span v-if="current <= n" class="u-icon">{{ n }}</span>
            <svg
              v-else
              class="u-icon"
              viewBox="64 64 896 896"
              data-icon="check"
              aria-hidden="true"
              focusable="false"
            >
              <path
                d="M912 190h-69.9c-9.8 0-19.1 4.5-25.1 12.2L404.7 724.5 207 474a32 32 0 0 0-25.1-12.2H112c-6.7 0-10.4 7.7-6.3 12.9l273.9 347c12.8 16.2 37.4 16.2 50.3 0l488.4-618.9c4.1-5.1.4-12.8-6.3-12.8z"
              />
            </svg>
          </div>
          <div class="m-steps-content">
            <div class="u-steps-title">
              {{ stepsLabel[n - 1] }}
            </div>
            <div
              v-show="stepsDesc[n - 1]"
              class="u-steps-description"
              :style="`max-width: ${descMaxWidth}px;`"
            >
              {{ stepsDesc[n - 1] }}
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
<script setup>
import { ref, watch } from "vue";
defineOptions({
  name: "HwzSteps",
});
const props = defineProps({
  stepsLabel: {
    // 步骤标题数组
    type: Array,
    default: () => [],
  },
  stepsDesc: {
    // 步骤描述数组
    type: Array,
    default: () => [],
  },
  totalSteps: {
    // 步骤总数
    type: Number,
    default: 3,
  },
  currentStep: {
    // 当前选中的步骤
    type: Number,
    default: 1,
  },
  totalWidth: {
    // 步骤条总宽度
    type: Number,
    default: 900,
  },
  descMaxWidth: {
    // 描述文本最大宽度
    type: Number,
    default: 140,
  },
  allowJump: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits(["change"]);

// 若当前选中步骤超过总步骤数，则默认选择步骤1
const current = ref(
  props.currentStep > props.totalSteps ? 1 : props.currentStep,
);

watch(
  () => props.currentStep,
  (newVal) => {
    current.value = newVal > props.totalSteps ? 1 : newVal;
  },
);

function onChange(index) {
  // 点击切换选择步骤
  // e.stopPropagation()
  if (!props.allowJump) {
    return;
  }
  if (current.value !== index) {
    current.value = index;
    emit("change", index);
  }
}
</script>
<style lang="scss" scoped>
$themeColor: #3992bc;
.m-steps-area {
  margin: 0px auto;
  .m-steps {
    padding: 24px 0;
    display: flex;
    .m-steps-item {
      display: inline-block;
      overflow: hidden;
      font-size: 16px;
      line-height: 32px;
      &:not(:last-child) {
        margin-right: 16px;
        flex: 1; // 弹性盒模型对象的子元素都有相同的长度，且忽略它们内部的内容
      }
      .m-info-wrap {
        display: inline-block;
        // cursor: pointer;
        .m-steps-icon {
          display: inline-block;
          margin-right: 8px;
          width: 32px;
          height: 32px;
          border-radius: 50%;
          text-align: center;
        }
        .m-steps-content {
          display: inline-block;
          vertical-align: top;
          .u-steps-title {
            position: relative;
            display: inline-block;
            padding-right: 16px;
          }
          .u-steps-description {
            font-size: 14px;
            word-wrap: break-word;
          }
        }
      }
    }
    .u-tail {
      background: #e8e8e8;
      position: absolute;
      top: 16px;
      left: 100%;
      display: block;
      width: 3000px;
      height: 1px;
      content: "";
    }
    .finished {
      &:hover {
        .m-steps-content {
          .u-steps-title {
            color: $themeColor;
          }
          .u-steps-description {
            color: $themeColor;
          }
        }
      }
      .m-steps-icon {
        background: #fff;
        border: 1px solid rgba(0, 0, 0, 0.25);
        border-color: $themeColor;
        .u-icon {
          fill: $themeColor;
          width: 16px;
          height: 16px;
          vertical-align: top;
          margin-top: 8px;
        }
      }
      .m-steps-content {
        color: rgba(0, 0, 0, 0.65);
        .u-steps-title {
          color: rgba(0, 0, 0, 0.65);
          &:after {
            @extend .u-tail;
            background: $themeColor;
          }
        }
        .u-steps-description {
          color: #8799aa;
        }
      }
    }
    .process {
      .m-steps-icon {
        background: $themeColor;
        border: 1px solid rgba(0, 0, 0, 0.25);
        border-color: $themeColor;
        .u-icon {
          color: #fff;
        }
      }
      .m-steps-content {
        color: rgba(0, 0, 0, 0.65);
        .u-steps-title {
          font-weight: 600;
          //   color: #445C86;
          color: #445c86;
          &:after {
            @extend .u-tail;
          }
        }
        .u-steps-description {
          color: rgba(0, 0, 0, 0.65);
        }
      }
    }
    .last-process {
      .m-steps-icon {
        background: $themeColor;
        border: 1px solid rgba(0, 0, 0, 0.25);
        border-color: $themeColor;
        .u-icon {
          color: #fff;
        }
      }
      .m-steps-content {
        color: rgba(0, 0, 0, 0.65);
        .u-steps-title {
          font-weight: 600;
          color: #445c86;
        }
        .u-steps-description {
          color: rgba(0, 0, 0, 0.65);
        }
      }
    }
    .middle-wait {
      &:hover {
        .m-steps-icon {
          border: 1px solid $themeColor;
          .u-icon {
            color: $themeColor;
          }
        }
        .m-steps-content {
          .u-steps-title {
            color: $themeColor;
          }
          .u-steps-description {
            color: $themeColor;
          }
        }
      }
      .m-steps-icon {
        background: #fff;
        border: 1px solid rgba(0, 0, 0, 0.25);
        .u-icon {
          color: rgba(0, 0, 0, 0.25);
        }
      }
      .m-steps-content {
        color: rgba(0, 0, 0, 0.65);
        .u-steps-title {
          color: #8799aa;
          &:after {
            @extend .u-tail;
          }
        }
        .u-steps-description {
          color: #8799aa;
        }
      }
    }
    .last-wait {
      margin-right: 0;
      &:hover {
        .m-steps-icon {
          border: 1px solid $themeColor;
          .u-icon {
            color: $themeColor;
          }
        }
        .m-steps-content {
          .u-steps-title {
            color: $themeColor;
          }
          .u-steps-description {
            color: $themeColor;
          }
        }
      }
      .m-steps-icon {
        background: #fff;
        border: 1px solid rgba(0, 0, 0, 0.25);
        .u-icon {
          color: rgba(0, 0, 0, 0.25);
        }
      }
      .m-steps-content {
        color: rgba(0, 0, 0, 0.65);
        .u-steps-title {
          color: #8799aa;
        }
        .u-steps-description {
          color: #8799aa;
        }
      }
    }
  }
}
</style>
