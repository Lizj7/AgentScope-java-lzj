import { ref } from 'vue';
import { getSelectLists } from '@/pages/FS_riskagent/apis/common';

const processListToMap = (list) => {
  if (!Array.isArray(list)) return {};
  return list.reduce((acc, { sortName, sortNo }) => {
    if (sortName && sortNo) acc[sortName] = sortNo;
    return acc;
  }, {});
};

// 从字典列表中取第一条记录的指定字段值
const getFirstItemValue = (list, field = 'sortName') => {
  if (!Array.isArray(list) || list.length === 0) return '';
  return list[0]?.[field] || '';
};

export function useDictData() {
  const toolNameMap = ref({});
  const stageNameMap = ref({});
  // 简单对话型 agent 的 ID（仅展示 markdown，不走阶段进展流程），从字典接口获取
  const simpleAgentId = ref('');

  const loadDictData = () => {
    const params = {
      topSorts: 'RISK_AGENT_TOOL_NAME,RISK_AGENT_STAGE_NAME,RISK_AGENT_SIMPLE_AGENT_ID',
    };
    getSelectLists(params).then((res) => {
      toolNameMap.value = processListToMap(res.result.RISK_AGENT_TOOL_NAME);
      stageNameMap.value = processListToMap(res.result.RISK_AGENT_STAGE_NAME);
      simpleAgentId.value = getFirstItemValue(res.result.RISK_AGENT_SIMPLE_AGENT_ID);
    });
  };

  return { toolNameMap, stageNameMap, simpleAgentId, loadDictData };
}
