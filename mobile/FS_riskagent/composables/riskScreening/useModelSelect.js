import { ref } from 'vue';

const DEFAULT_MODEL = { modelName: '', modelCode: '' };
// 主-子智能体架构下默认不显式锁定子智能体，由主智能体（Super-Agent）自主对话与调度
const DEFAULT_AGENT = { modelName: '请选择智能体', modelCode: '' };

export function useModelSelect({
  model = DEFAULT_MODEL,
  agent = DEFAULT_AGENT,
} = {}) {
  // 当前选中的模型
  const currenBigModel = ref({ ...model });
  // 当前选中的智能体
  const currentAgent = ref({ ...agent });

  // 模型选择回调
  const onModelSelect = (data) => {
    console.log("selected agent:", data);
    currenBigModel.value = data;
  };

  // 智能体选择回调
  const onAgentSelect = (data) => {
    console.log("selected agent:", data);
    currentAgent.value = data;
  };

  return { currenBigModel, currentAgent, onModelSelect, onAgentSelect };
}
