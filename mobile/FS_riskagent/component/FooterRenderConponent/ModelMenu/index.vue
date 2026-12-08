<template>
  <Popover
    v-model="showPopover"
    :offset="[-10, 10]"
    :actions="allModelList"
    :activeId="[currentBigCode]"
    :actionStyle="actionStyle"
    :actionTextStyle="actionTextStyle"
    showSuccess
    @handleSelect="handleSelect"
  >
    <template #reference>
      <div
        class="knowledg-select"
        @touchstart.stop.prevent="showPopover = !showPopover"
      >
        <img class="select-icon" :src="currentIcon" alt="" />
      </div>
    </template>
  </Popover>
</template>

<script setup>
import { ref, onMounted, reactive, watch, computed } from "vue";
import Popover from "@/pages/FS_riskagent/component/Popover.vue";
import { pxTovw } from "@/pages/FS_riskagent/utils/tools";
import { alertMessage } from "@/common/utils/toolJS/messageToast";
import { agentModel } from "@/pages/FS_riskagent/apis/agent";
import modelIcon1 from "@/pages/FS_riskagent/assets/model_icon1.png";
import modelIcon2 from "@/pages/FS_riskagent/assets/model_icon2.png";

const emits = defineEmits(["close", "handleModelClick", "update:modelCode"]);

const props = defineProps({
  // 外部传入的当前模型 code（用于受控模式）
  selectModelCode: {
    type: String,
    default: "",
  },
  // 是否展示模型名称文字
  showText: {
    type: Boolean,
    default: false,
  },
  // 是否正在回答中（回答中禁止切换模型）
  streamStatus: {
    type: Boolean,
    default: false,
  },
});

const showPopover = ref(false);

// 模型列表，格式 [{ text, value }]
const allModelList = ref([]);

// 当前选中的大模型
const currenBigModel = ref({ modelName: "", modelCode: "" });

const actionStyle = reactive({
  textAlign: "left",
  marginBottom: "0",
  padding: `${pxTovw(15)} 0`,
});

const actionTextStyle = reactive({
  fontSize: pxTovw(28),
});

// 当前模型 code（用于高亮选中项）
const currentBigCode = computed(() => currenBigModel.value?.modelCode ?? "");

// 当前模型图标
const currentIcon = computed(() => {
  const name = (currenBigModel.value?.modelName || "").toLowerCase();
  if (name.includes("deepseek")) return modelIcon2;
  if (name.includes("qwen")) return modelIcon1;
  return modelIcon2;
});

const getModelObj = (code) => {
  const modelObj = allModelList.value.find((item) => item.value == code) ?? {};
  return {
    modelCode: modelObj.value,
    modelName: modelObj.text,
  };
};

// 选择模型
const handleSelect = (data) => {
  if (props.streamStatus) {
    alertMessage("正在回答中");
    return;
  }
  currenBigModel.value = getModelObj(data.value);
  emits("handleModelClick", currenBigModel.value);
  emits("update:modelCode", currenBigModel.value.modelCode);
};

// 待设置的模型 code（在接口返回前列表为空时缓存，返回后补执行）
const pendingModelCode = ref("");

// 外部设置当前模型（code 可为模型索引 value 或模型名称 text）
const setModel = (code = "") => {
  if (!code) return;
  // 列表未加载完成时缓存，等待 onMounted 接口返回后补执行
  if (allModelList.value.length === 0) {
    pendingModelCode.value = code;
    return;
  }
  // 优先按 value 匹配，其次按 text（模型名称）匹配
  let modelObj = allModelList.value.find((item) => item.value == code);
  if (!modelObj) {
    modelObj = allModelList.value.find((item) => item.text === code);
  }
  if (modelObj) {
    currenBigModel.value = { modelCode: modelObj.value, modelName: modelObj.text };
    emits("handleModelClick", currenBigModel.value);
    emits("update:modelCode", currenBigModel.value.modelCode);
  }
};

// 外部传入 selectModelCode 变化时同步
watch(
  () => props.selectModelCode,
  (val) => {
    if (val) {
      setModel(val);
    }
  }
);

onMounted(async () => {
  try {
    const res = await agentModel();
    const models = res?.models ?? [];
    allModelList.value = models.map((item, index) => ({
      text: item,
      value: String(index),
    }));
    // 若外部已通过 setModel 缓存了待设置模型，优先使用缓存值
    if (pendingModelCode.value) {
      const pending = pendingModelCode.value;
      pendingModelCode.value = "";
      setModel(pending);
      return;
    }
    // 默认选中接口返回的默认模型
    const defaultModel = res?.defaultModel;
    const defaultItem =
      allModelList.value.find((item) => item.text === defaultModel) ??
      allModelList.value[0];
    if (defaultItem) {
      currenBigModel.value = {
        modelCode: defaultItem.value,
        modelName: defaultItem.text,
      };
      emits("handleModelClick", currenBigModel.value);
      emits("update:modelCode", currenBigModel.value.modelCode);
    }
  } catch (error) {
    console.log("获取大模型列表失败:", error);
  }
});

defineExpose({ setModel });
</script>

<style lang="scss" scoped>
.knowledg-select {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-radius: 16px;
  padding: 0 8px;
}
.select-icon {
  width: 32px;
  height: 32px;
}
.model-name {
  padding: 0 10px;
  font-size: 22px;
  color: #7e7e7e;
}
.arrow {
  width: 40px;
}
.select-text {
  font-size: 25px;
  margin-left: 10px;
}
.tips {
  margin-left: 10px;
  font-size: 22px;
  color: #8d8d8d;
}
.select-item {
  height: 50px;
  display: flex;
  align-items: center;
  margin-bottom: 10px;
}
</style>
