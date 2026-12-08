<template>
  <div class="chat-input-bar">
    <!-- 使用 ChatInput 组件统一管理文本/语音输入、发送/停止按钮、文件选择入口 -->
    <!-- 已选图片预览列表，支持点击预览和删除 -->
    <ImgPreviewList
      v-if="previewImages.length > 0"
      class="chat-preview-wrap"
      :images="previewImages"
      :img-item-width="pxTovw(120)"
      :img-item-height="pxTovw(120)"
      showDelIcon
      @delImage="handleDelImage"
    />
    <ChatInput
      ref="chatInputRef"
      v-model="inputValue"
      v-model:openSelectFile="showSelectStatus"
      :isreply="isReply"
      :placeholder="placeholder"
      :showFileIcon="showFileIcon"
      :inputDisabled="previewImages.length > 0"
      @inputSendMsg="handleInputSendText"
      @handleStopChat="$emit('handleStopChat')"
      @keyboardEvent="onKeyboardEvent"
      @chatInputOnchange="onChatInputChange"
    >
      <template #input-left>
        <ModelMenu
          ref="modelMenuRef"
          showText
          v-if="!hideMode"
          :streamStatus="streamStatus"
          @handleModelClick="$emit('handleModelClick', $event)"
        />
      </template>
    </ChatInput>
    <!-- 文件选择弹层（相机/相册/文件） -->
    <SelectFile
      v-if="showSelectStatus"
      :showBtns="selectFileBtns"
      @selectFileTypeFun="handleSelectFileType"
    />
  </div>
</template>

<script setup>
import { ref, watch } from "vue";
import ChatInput from "@/pages/FS_riskagent/views/riskScreening/chatInput.vue";
import ModelMenu from "@/pages/FS_riskagent/component/FooterRenderConponent/ModelMenu/index.vue";
import SelectFile from "@/pages/FS_riskagent/component/FooterRenderConponent/SelectFile/index.vue";
import { chooseBase64ImageFun } from "@/pages/FS_riskagent/component/FooterRenderConponent/useHooks";
import { agentUploadImg, agentImgPreview } from "@/pages/FS_riskagent/apis/agent/index.js";
import ImgPreviewList from "@/pages/FS_riskagent/component/ImgPreviewList/index.vue";
import { createFileSelect, pxTovw } from "../../utils/tools";
import { alertMessage } from "@/common/utils/toolJS/messageToast";

const props = defineProps({
  // v-model 绑定的输入文本
  modelValue: {
    type: String,
    default: "",
  },
  // 是否正在发送（控制发送/停止按钮切换）
  isReply: {
    type: Boolean,
    default: false,
  },
  // 输入框占位提示
  placeholder: {
    type: String,
    default: "请输入任务目标，支持选择智能体",
  },
  // 是否显示文件选择图标
  showFileIcon: {
    type: Boolean,
    default: true,
  },
  // 是否隐藏模型选择菜单
  hideMode: {
    type: Boolean,
    default: false,
  },
  // 是否正在回答中（透传给 ModelMenu，回答中禁止切换模型）
  streamStatus: {
    type: Boolean,
    default: false,
  },
  // 文件选择弹层可选类型
  selectFileBtns: {
    type: Array,
    default: () => ["camera", "album", "file"],
  },
  // 是否已选择智能体（有图片时必须选择智能体才能发送）
  agentSelected: {
    type: Boolean,
    default: false,
  },
});

const emits = defineEmits([
  "update:modelValue",
  "handleSend",
  "handleStopChat",
  "keyboardEvent",
  "inputChange",
  "selectImage",
  "selectFile",
  "handleModelClick",
]);

const chatInputRef = ref(null);
const modelMenuRef = ref(null);
const showSelectStatus = ref(false);

const previewImages = ref([]);

// 删除指定索引的预览图片
const handleDelImage = (index) => {
  previewImages.value.splice(index, 1);
  emits("selectImage", previewImages.value);
};

// 双向绑定输入值
const inputValue = ref(props.modelValue);
// 同步外部 modelValue 变化
watch(
  () => props.modelValue,
  (val) => {
    if (val !== inputValue.value) {
      inputValue.value = val;
    }
  }
);
// 内部变化时通知外部
watch(inputValue, (val) => {
  emits("update:modelValue", val);
});

// ChatInput 发送回调（主-子智能体架构下未手选智能体也允许发图，由主智能体自动调度）
const handleInputSendText = () => {
  emits("handleSend", inputValue.value);
};

// ChatInput 键盘事件回调
const onKeyboardEvent = (type) => {
  emits("keyboardEvent", type);
};

// ChatInput 输入内容变化回调
const onChatInputChange = (val) => {
  emits("inputChange", val);
};


// 保存的图片路径
const imgPathList = ref([]);
// 文件选择弹层回调
const handleSelectFileType = async (type) => {
  showSelectStatus.value = false;
  if (["camera", "album"].includes(type)) {
    try {
      const imageList = await chooseBase64ImageFun({
        sourceType: [type],
        count: 1,
      });
      if (imageList?.length === 1) {
        const params = {
          fileBase64: imageList[0]
        };
        agentUploadImg(params)
          .then(res => {
            imgPathList.value = [res.result];
            agentImgPreview({ path: res.result })
              .then(rsp => {
                previewImages.value = [rsp.dataUrl];
                emits("selectImage", previewImages.value);
              });
          });
      }
    } catch (err) {
      console.log("选择图片失败:", err);
    }
    return;
  }
  if (type === "file") {
    try {
      const files = await createFileSelect({ type: "file", multiple: false });
      if (files?.length > 0) {
        emits("selectFile", files);
      }
    } catch (err) {
      console.log("选择文件失败:", err);
    }
  }
};

// 暴露方法：外部设置输入框值并聚焦
const setChatInputValue = (text) => {
  inputValue.value = text;
};
const focusInput = () => {
  chatInputRef.value?.handleFocusing();
};
// 转发 ModelMenu 的 setModel 方法，供外部设置当前选中模型
const setModel = (code) => {
  modelMenuRef.value?.setModel(code);
};

// 清空已选图片预览列表及图片路径
const clearImages = () => {
  previewImages.value = [];
  imgPathList.value = [];
};

// 获取当前已选图片列表（供父组件在发送消息时读取）
const getImages = () => imgPathList.value[0];

defineExpose({ setChatInputValue, focusInput, setModel, clearImages, getImages });
</script>

<style scoped lang="scss">
.chat-input-bar {
  margin-top: 20px;
  // 图片预览区域：白色半透明背景、圆角，与输入框风格统一
  .chat-preview-wrap {
    background: rgba(255, 255, 255, 0.75);
    box-shadow: 0px 4px 12px 0px rgba(191, 205, 237, 0.2);
    border-radius: 16px;
    padding: 8px 24px;
    margin-bottom: 12px;
    overflow: hidden;
  }
  // ChatInput 组件容器：撑满宽度，背景圆角与原录入区域一致
  :deep(.chat-input-container) {
    width: 100%;
    .input-content {
      min-height: 96px;
    }
    // 失焦占位节点
    .input-blue-node {
      background: rgba(255, 255, 255, 0.75);
      box-shadow: 0px 4px 12px 0px rgba(191, 205, 237, 0.2);
      border-radius: 16px;
      min-height: 96px;
      padding: 0 24px;
      .input-center {
        .no-focusing {
          font-size: 22px;
          color: #7e7e7e;
        }
      }
    }
    // 聚焦输入框节点
    .input-focus-node {
      // background: rgba(255, 255, 255, 0.75);
      // box-shadow: 0px 4px 12px 0px rgba(191, 205, 237, 0.2);
      // border-radius: 16px;
      // padding: 16px 24px;
      .input-textarea {
        font-size: 28px;
        color: #333333;
        padding: 0 !important;
      }
    }
  }
}
</style>
