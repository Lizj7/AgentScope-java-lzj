<template>
  <div class="chat-input-container no-select">
    <div class="input-content">
      <slot name="topContent" />
      <div class="input-focus-node">
        <div class="input-left fl_center" v-show="!isMultiLine && !isCancelVoice && !isVoiceStatus">
          <slot name="input-left" />
        </div>
        <!-- 语音模式 -->
        <div class="voice-node fl_center" v-show="isVoiceModel">
          <div ref="voiceNodeRef" style="width: 100%; height: 100%">
            <div class="voice-tips">{{ voiceTps }}</div>
          </div>
          <div class="animaition-node" v-if="isCancelVoice">
            <span class="audio-wave-text" v-for="(delay, i) in waveDelays" :key="i" :style="{ animationDelay: delay }" />
          </div>
          <div class="cancel-tips fl_center" v-if="isVoiceStatus && !isCancelVoice">松开 取消</div>
        </div>
        <!-- 文本输入 -->
        <van-field
          v-show="!isVoiceModel"
          ref="textareaRef"
          class="input-textarea"
          :style="fieldStyle"
          v-model="inputText"
          :placeholder="placeholder || '发消息'"
          type="textarea"
          rows="1"
          autosize
          enterkeyhint="send"
          :disabled="inputDisabled"
          @keydown.enter.prevent="handleSendMsg"
          @blur="handleBlur"
          @focus="handleFocus"
          @update:model-value="(val) => $emit('chatInputOnchange', val)"
        />
        <!-- 右侧操作区（单行时） -->
        <div class="input-right fl_align_center" v-show="!isMultiLine && !isCancelVoice && !isVoiceStatus">
          <ActionIcons
            :show-voice="(isVoiceModel || !inputText) && !isreply && !inputDisabled"
            :show-send="(inputDisabled || !!inputText) && !isreply"
            :show-stop="isreply"
            :show-file="!inputText && showFileIcon && !inputDisabled && !isVoiceModel"
            :is-voice-model="isVoiceModel"
            :is-open-select-file="isOpenSelectFile"
            @toggle-voice="handleCheckVoice"
            @send="handleSendMsg"
            @stop="$emit('handleStopChat')"
            @toggle-file="isOpenSelectFile = !isOpenSelectFile"
          />
        </div>
      </div>
    </div>
    <!-- 右侧操作区（多行时移至底部） -->
    <div class="input-footer-node fl_align_center" v-show="isMultiLine">
      <div class="footer-left">
        <slot name="footer-left" />
      </div>
      <div class="footer-right fl_align_center" v-show="!isCancelVoice">
        <ActionIcons
          :show-voice="(isVoiceModel || !inputText) && !isreply && !inputDisabled"
          :show-send="(inputDisabled || !!inputText) && !isreply"
          :show-stop="isreply"
          :show-file="showFileIcon && !inputDisabled && !isVoiceModel"
          :is-voice-model="isVoiceModel"
          :is-open-select-file="isOpenSelectFile"
          @toggle-voice="handleCheckVoice"
          @send="handleSendMsg"
          @stop="$emit('handleStopChat')"
          @toggle-file="isOpenSelectFile = !isOpenSelectFile"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, computed, h } from "vue";
import { debounce } from "lodash";
import { pxTovw } from "../../utils/tools";
import { alertMessage } from "@/common/utils/toolJS/messageToast";
import { tt_getUserInfo } from "@/common/utils/toolJS/JS_SDK_API";
import ImageJson1 from "../../assets/baseImage1.json";
import ImageJson2 from "../../assets/baseImage2.json";

// ============ 子组件：操作图标区（消除模板重复） ============
const ActionIcons = {
  props: {
    showVoice: Boolean,
    showSend: Boolean,
    showStop: Boolean,
    showFile: Boolean,
    isVoiceModel: Boolean,
    isOpenSelectFile: Boolean,
  },
  emits: ["toggle-voice", "send", "stop", "toggle-file"],
  setup(props, { emit }) {
    const iconStyle = { width: pxTovw(45), height: pxTovw(45), flexShrink: "0" };
    const mlStyle = { marginLeft: pxTovw(20) };
    return () => {
      const icons = [];
      if (props.showFile) {
        icons.push(
          h("img", {
            style: { ...iconStyle },
            src: props.isOpenSelectFile ? ImageJson2.close_file_icon : ImageJson2.add_file_icon,
            alt: "",
            onClick: () => emit("toggle-file"),
          })
        );
      }
      if (props.showVoice) {
        icons.push(
          h("img", {
            style: { ...iconStyle, ...mlStyle },
            src: props.isVoiceModel ? ImageJson1.iconInput1 : ImageJson1.iconVoice2,
            alt: "",
            onTouchstart: (e) => {
              e.stopPropagation();
              e.preventDefault();
              emit("toggle-voice");
            },
          })
        );
      }
      if (props.showSend) {
        icons.push(
          h("img", {
            style: { ...iconStyle, ...mlStyle },
            src: ImageJson2.sendMsg1,
            alt: "",
            onTouchstart: (e) => {
              e.stopPropagation();
              e.preventDefault();
              emit("send");
            },
          })
        );
      }
      if (props.showStop) {
        icons.push(
          h("img", {
            style: { ...iconStyle, ...mlStyle },
            src: ImageJson1.stop1,
            alt: "",
            onTouchstart: (e) => {
              e.stopPropagation();
              e.preventDefault();
              emit("stop");
            },
          })
        );
      }

      return h("div", { style: { display: "flex", alignItems: "center" } }, icons);
    };
  },
};

// ============ Props & Emits ============
const emits = defineEmits([
  "update:modelValue",
  "update:openSelectFile",
  "keyboardEvent",
  "voiceStatusOnchange",
  "cancelVoiceOnchange",
  "voiceModelChnage",
  "inputSendMsg",
  "handleStopChat",
  "chatInputOnchange",
]);

const props = defineProps({
  modelValue: { type: String, default: "" },
  placeholder: { type: String, default: "" },
  isreply: { type: Boolean, default: false },
  showFileIcon: { type: Boolean, default: false },
  openSelectFile: { type: Boolean, default: false },
  inputDisabled: { type: Boolean, default: false },
});

// ============ 状态 ============
const textareaRef = ref(null);
const voiceNodeRef = ref(null);
const textareaHeight = ref(0);
const isVoiceModel = ref(false);
const voiceTps = ref("按住 说话");
const inputIsFocusing = ref(false);
const isVoiceStatus = ref(false);
const isCancelVoice = ref(false);

let resizeObserver = null;
let voiceTimer = null;
let touchStart = 0;
let touchEnd = 0;

// ============ 计算属性 ============
const inputText = computed({
  get: () => props.modelValue,
  set: (v) => emits("update:modelValue", v),
});

const isOpenSelectFile = computed({
  get: () => props.openSelectFile,
  set: (v) => emits("update:openSelectFile", v),
});
const fieldStyle = computed(() => {
  const m = isMultiLine.value ? pxTovw(20) : 0;
  return { margin: `${m} ${m} 0` };
});

/** 是否多行（超过 1 行时右侧图标移至底部） */
const isMultiLine = computed(() => textareaHeight.value > 48);

/** 声波动画延迟（固定生成一次，避免每次渲染重新随机） */
const waveDelays = Array.from({ length: 30 }, () => (Math.random() * 0.8 + 0.1).toFixed(2) + "s");

// ============ 输入框操作 ============
const inputBlurFun = debounce(() => {
  textareaRef.value?.blur();
  inputIsFocusing.value = false;
});

const handleFocusing = () => {
  if (props.inputDisabled) return;
  inputIsFocusing.value = true;
  nextTick(() => {
    textareaRef.value?.focus();
    emits("keyboardEvent", true);
  });
};

const handleBlur = () => {
  inputIsFocusing.value = false;
  emits("keyboardEvent", false);
  // 防止失焦后滚动位置重置
  const el = textareaRef.value?.$el?.querySelector("textarea");
  if (el) {
    const saved = el.scrollTop;
    nextTick(() => {
      if (el.scrollTop !== saved) el.scrollTop = saved;
    });
  }
};

const handleFocus = () => {
  inputIsFocusing.value = true;
  emits("keyboardEvent", true);
};

const handleSendMsg = () => {
  // 已选图片时允许无文本发送
  if (!inputText.value.trim() && !props.inputDisabled) return;
  emits("inputSendMsg");
  inputBlurFun();
};

// ============ 语音/文本切换 ============
const handleCheckVoice = () => {
  if (props.inputDisabled) return;
  // 录音中点击切换 → 放弃录音
  if (isVoiceModel.value && isVoiceStatus.value) {
    stopVoiceRecord();
    isVoiceStatus.value = false;
    isCancelVoice.value = false;
  }
  isVoiceModel.value = !isVoiceModel.value;
  if (!isVoiceModel.value) {
    inputBlurFun();
  }
  emits("voiceModelChnage", isVoiceModel.value);
};

// ============ 语音录音 ============
const startVoiceRecord = async () => {
  // 通过 tt_getUserInfo 获取操作员号作为 userId
  let userId = '';
  try {
    const { operNo } = await tt_getUserInfo();
    userId = operNo || '';
  } catch (err) {
    console.warn('获取用户信息失败', err);
  }
  // 生成发送流水号：时间戳(13位) + 纯数字随机串补齐，总长32位
  const senderJournalNo = (Date.now().toString() + Array.from({ length: 19 }, () => Math.floor(Math.random() * 10)).join('')).slice(0, 32);
  console.log('args', {
      startParams: '0404|0049|AIASA006|' + userId + '|' + senderJournalNo + '|4||16000|'
  })
  tt.invokeCustomAPI({
    name: "openVoiceRecord",
    args: {
      asrType: '3',
      startParams: '0404|0049|AIASA006|' + userId + '|' + senderJournalNo + '|4||16000|'
    },
    success: (res) => {
      console.log('success', res)
    },
    fail: (err) => {
      startVoiceRecord();
    },
  });
};

const stopVoiceRecord = () => {
  tt.invokeCustomAPI({
    name: "cancelVoiceRecord",
    args: {},
    fail: (err) => console.warn("关闭麦克风失败", err),
  });
};

const handleVoiceEnd = () => {
  const duration = touchEnd - touchStart;
  if (duration < 1500) {
    alertMessage("说话时间太短");
    stopVoiceRecord();
    voiceTps.value = "按住 说话";
    return;
  }
  voiceTps.value = "正在识别中...";
  voiceTimer = setTimeout(() => {
    if (!inputText.value) {
      alertMessage("未识别到语音，请再清晰地说一次");
    }
    stopVoiceRecord();
    clearTimeout(voiceTimer);
    voiceTimer = null;
    voiceTps.value = "按住 说话";
    isVoiceModel.value = false;
    emits("voiceModelChnage", false);
  }, 1500);
};

// ============ 语音触摸事件 ============
const initVoiceTouchEvents = () => {
  const target = voiceNodeRef.value;
  if (!target) return;
  let isInside = false;

  target.addEventListener("touchstart", (e) => {
    touchStart = Date.now();
    inputText.value = "";
    isCancelVoice.value = true;
    isVoiceStatus.value = true;
    const { clientX, clientY } = e.touches[0];
    const rect = target.getBoundingClientRect();
    isInside = clientX >= rect.left && clientX <= rect.right && clientY >= rect.top;
    emits("cancelVoiceOnchange", isCancelVoice.value);
    emits("voiceStatusOnchange", isVoiceStatus.value);
    startVoiceRecord();
  });

  target.addEventListener("touchmove", (e) => {
    const { clientX, clientY } = e.touches[0];
    const rect = target.getBoundingClientRect();
    const inside = clientX >= rect.left && clientX <= rect.right && clientY >= rect.top;
    if (inside !== isInside) {
      isInside = inside;
      isCancelVoice.value = inside;
      if (!inside) inputText.value = "";
    }
    emits("cancelVoiceOnchange", isCancelVoice.value);
  });

  target.addEventListener("touchend", () => {
    touchEnd = Date.now();
    isVoiceStatus.value = false;
    if (!isCancelVoice.value) {
      alertMessage("语音已取消");
      inputText.value = "";
      stopVoiceRecord();
    } else {
      isCancelVoice.value = false;
      handleVoiceEnd();
    }
    emits("cancelVoiceOnchange", isCancelVoice.value);
    emits("voiceStatusOnchange", isVoiceStatus.value);
  });
};

// ============ textarea 高度监听 ============
const observeTextareaHeight = () => {
  const el = textareaRef.value?.$el?.querySelector("textarea");
  if (!el) return;
  resizeObserver = new ResizeObserver((entries) => {
    textareaHeight.value = entries[0].target.offsetHeight;
  });
  resizeObserver.observe(el);
};

// ============ 生命周期 ============
onMounted(() => {
  nextTick(() => {
    observeTextareaHeight();
    initVoiceTouchEvents();
  });

  if (tt?.addCustomEventListener) {
    tt.addCustomEventListener("recordResult", (res) => {
      if (!isVoiceModel.value) return;
      console.log('401', res)
      const { data } = res;
      if (data) inputText.value = data;
    });
  }
});

onUnmounted(() => {
  resizeObserver?.disconnect();
  resizeObserver = null;
  clearTimeout(voiceTimer);
  voiceTimer = null;
});

// ============ 暴露 ============
defineExpose({
  handleFocusing,
  inputBlurFun,
  textareaHeight,
});
</script>

<style lang="scss" scoped>
$inputH: 90px;
.chat-input-container {
  position: relative;
  border-radius: 32px;
  overflow: hidden;
  background-color: #fff;
  box-shadow: 0px 4px 22px 0px rgba(6, 48, 91, 0.2);
  height: 100%;
  --van-cell-border-color: none;
  :deep(.van-cell) {
    padding: 0;
  }
}

.input-content {
  position: relative;
  min-height: $inputH;
  height: 100%;
  display: flex;
  align-items: center;
}

.input-focus-node {
  display: flex;
  align-items: center;
  width: 100%;
  height: 100%;
  .input-left {
    padding-left: 20px;
    margin-right: 10px;
  }
  .input-right {
    padding-right: 20px;
    flex-shrink: 0;
  }
}

.input-footer-node {
  padding: 10px 20px 20px;
  .footer-left {
    flex: 1;
  }
  .footer-right {
    flex-shrink: 0;
  }
}

// ============ 输入框 ============
.input-textarea {
  font-family: PingFangSC-Regular;
  font-size: 25px;
  color: #333;
  font-weight: 400;
  max-height: 228px;
  overflow-y: auto;
  flex: 1;
  :deep(.van-field__control) {
    height: auto;
    min-height: 28px;
    max-height: 228px;
    overflow-y: auto;
    // line-height: 40px;
    padding-right: 18px;
  }
  :deep(textarea) {
    &::placeholder {
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }
}

// ============ 图标 ============
.icon {
  width: 45px;
  height: 45px;
  flex-shrink: 0;
}

// ============ 语音模式 ============
.voice-node {
  width: 100%;
  height: $inputH;
  position: relative;
  .voice-tips {
    width: 100%;
    height: 100%;
    font-family: PingFangSC-Medium;
    font-size: 28px;
    color: #333;
    text-align: center;
    font-weight: 500;
    line-height: $inputH;
  }
  .animaition-node {
    position: absolute;
    inset: 0;
    background: #248cf5;
    box-shadow: 0 2px 6px rgba(36, 140, 245, 0.2);
    display: flex;
    align-items: center;
    justify-content: center;
    z-index: 1;
    .audio-wave-text {
      background: #fff;
      width: 6px;
      height: 9px;
      margin: 0 5px;
      border-radius: 7px;
      display: inline-block;
      animation: wave 0.18s ease-in-out infinite alternate;
      user-select: none;
      touch-action: none;
    }
    @keyframes wave {
      from {
        transform: scaleY(1);
      }
      to {
        transform: scaleY(4);
      }
    }
  }
  .cancel-tips {
    position: absolute;
    inset: 0;
    background: #fff;
    box-shadow: 0 2px 6px rgba(36, 140, 245, 0.2);
    font-family: PingFangSC-Medium;
    font-size: 28px;
    color: #248cf5;
    font-weight: 500;
    z-index: 1;
  }
}

// ============ 工具类 ============
.fl_align_center {
  display: flex;
  align-items: center;
}
.fl_center {
  display: flex;
  justify-content: center;
  align-items: center;
}
.ml_20 {
  margin-left: 20px;
}
</style>
