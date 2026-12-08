import { ref } from 'vue'
import { agentList, agentModel, agentWhiteList } from '@/apis/agent'
import { getSelectLists } from '@/apis/common'

function processListToMap(list) {
  if (!Array.isArray(list)) {
    return {}
  }
  return list.reduce((acc, { sortName, sortNo }) => {
    if (sortName && sortNo) {
      acc[sortName] = sortNo
    }
    return acc
  }, {})
}

/**
 * 基础元数据加载（单一职责）：
 * - 加载工具名称与阶段名称字典映射
 * - 加载今日舆情热点话题
 * - 加载可用模型列表与智能体列表
 */
export function useConversationDictAndTopics({ error }) {
  const agents = ref([])
  const models = ref([])
  const modelName = ref('')
  const toolNameMap = ref({})
  const stageNameMap = ref({})
  const hotTopics = ref([
    { title: '恒大暴雷事件影响', desc: '' },
    { title: '霍尔木兹海峡封闭', desc: '' },
    { title: '标题名称示例', desc: '' },
    { title: '舆情热点事件分析报告名称示例占位...', desc: '' },
    { title: '舆情事件分析名称占位', desc: '' }
  ])

  function loadDicts() {
    getSelectLists({
      topSorts: 'RISK_AGENT_TOOL_NAME,RISK_AGENT_STAGE_NAME'
    }).then((res) => {
      toolNameMap.value = processListToMap(res?.RISK_AGENT_TOOL_NAME)
      stageNameMap.value = processListToMap(res?.RISK_AGENT_STAGE_NAME)
    }).catch(() => {
      toolNameMap.value = {}
      stageNameMap.value = {}
    })
  }

  function loadHotTopics() {
    agentWhiteList()
      .then((res) => {
        if (res?.result?.data?.length) {
          const result = (res.result.data || [])
            .find((item) => item.hotMsgTypeCode === 'securities')
            ?.list?.slice(0, 6) || []
          hotTopics.value = result
        }
      })
      .catch(() => {
        // 热点获取失败保留默认占位列表
      })
  }

  async function loadModelsAndAgents(isStale) {
    const loaded = await Promise.allSettled([agentModel(), agentList()])
    if (isStale && isStale()) {
      return
    }
    if (loaded[0].status === 'fulfilled') {
      models.value = loaded[0].value.models
      modelName.value = loaded[0].value.defaultModel
    } else if (error) {
      error.value = loaded[0].reason?.message || '加载模型列表失败'
    }
    if (loaded[1].status === 'fulfilled') {
      agents.value = loaded[1].value.result || []
    }
  }

  return {
    agents,
    models,
    modelName,
    toolNameMap,
    stageNameMap,
    hotTopics,
    loadDicts,
    loadHotTopics,
    loadModelsAndAgents
  }
}
