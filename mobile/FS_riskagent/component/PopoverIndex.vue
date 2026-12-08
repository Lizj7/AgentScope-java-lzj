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
      <div class="knowledg-select" @touchstart.stop.prevent="showPopover = !showPopover">
        <img class="select-icon" :src="icon" alt="" />
        <div class="model-name" v-if="showText">
          {{ currentModel.modelName }}
        </div>
        <!-- 已选中且支持清除时，显示清除按钮；否则显示下拉箭头 -->
        <van-icon
          v-if="showText && clearable && hasSelection"
          class="clear-btn"
          color="#999999"
          name="clear"
          @touchstart.stop.prevent="handleClear"
        />
        <van-icon v-else-if="showText" :class="['arrow']" color="#999999" name="arrow-down" />
      </div>
    </template>
  </Popover>
</template>
<script setup>
import { ref, onMounted, reactive, watch, computed } from "vue";
import { storeToRefs } from "pinia";
import Popover from "@/pages/FS_riskagent/component/Popover.vue";
import { alertMessage } from "@/common/utils/toolJS/messageToast";
const emits = defineEmits(["close", "handleModelClick"]);
const props = defineProps({
  selectModelCode: {
    type: String,
    default: "",
  },
  showText: {
    type: Boolean,
    default: false,
  },
  allModelList: {
    type: Array,
    default: () => [],
  },
  bigIconObj:{
    type: Object, default: () => ({})
  },
  currenBigModel:{
    type: Object,
    default: () => ({}),
  },
  icon: { type: String, default: "", },
  clearable: { type: Boolean, default: false, },
});

const currentModel = ref(props.currenBigModel ?? {});
const showPopover = ref(false);
// 是否已选中有效值（modelCode 不为空）
const hasSelection = computed(() => {
  return !!currentModel.value?.modelCode;
});
const actionStyle = reactive({
  textAlign: "left",
  marginBottom: "0",
  padding: `15px 0`,
});
const actionTextStyle = reactive({
  fontSize: '28px',
});


const currentBigCode = computed(() => {
  const { modelCode } = currentModel.value;
  return getModelObj(modelCode).modelCode;
});

const getModelObj = (code) => {
  const modelObj = props.allModelList.find((item) => item.value == code) ?? {};
  return {
    modelCode: modelObj.value,
    modelName: modelObj.text,
  };
};
const handleSelect = (data) => {
  currentModel.value = getModelObj(data.value);
  emits("handleModelClick", currentModel.value);
};
// 清除已选中的值
const handleClear = () => {
  currentModel.value = { modelName: '请选择智能体', modelCode: '' };
  emits("handleModelClick", currentModel.value);
};
const setModel = (code = "") => {
  if (!code) return;
  currentModel.value = getModelObj(code);
};
watch(() => props.currenBigModel, (val) => {
  currentModel.value = val ?? {};
}, { deep: true });
onMounted(async () => {
//   try {
//     const { returnObject, exceptionCode, successed } = await getLargeModel();
//     if (returnObject && successed) {
//       const modelObj = props.allModelList.value.find((item) => item.modelType === returnObject);
//       if (modelObj) {
//         currenBigModel.value = getModelObj(modelObj.value);
//       }
//     } else {
//       currenBigModel.value = getModelObj("0003");
//     }
//   } catch (error) {
//     currenBigModel.value = getModelObj("0003");
//   }
});

defineExpose({ setModel });
</script>
<style lang="scss" scoped>
.knowledg-select {
    display: flex;
    align-items: center;
    justify-content: space-between;
    border-radius: 16px;
    border: 1px solid #fff;
    background: rgba(255,255,255,0.75);
    padding: 5px;
    min-width: 0;
    height:56px;
    overflow: hidden;
}
.select-icon {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}
.model-name {
  padding: 0 10px;
  font-size: 22px;
  color: #7e7e7e;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.arrow {
  width: 40px;
  flex-shrink: 0;
}
.clear-btn {
  margin-left: 5px;
  flex-shrink: 0;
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
