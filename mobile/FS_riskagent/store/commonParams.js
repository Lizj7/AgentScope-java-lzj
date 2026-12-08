import { defineStore, storeToRefs } from "pinia";
export const useCommonArgument = defineStore("commonArgument", {
  state: () => ({
    chatSessionId: "", //会话id
    currentDelSessionId: "", //删除会话id
    sceneCode: "0068", // 场景码
    streamStatus: false, // 流式状态
    showShareOpen: false, //分享弹窗状态
    channelCode: "", //渠道码
    questionList: [], //问题列表
    deepThink: false, //是否深度思考
    qaDeepSearch: false, // 分析研究
    intellLigentThink: false, //联网搜索标记
    showPhone: true, //表格是否点击联系人问题
    defaultSelectOptions: [],
    selectOptionMap: new Map(),
    //排除表单输入框聚焦情况
    isWorkflowInputFocus: false,
    showMessagePoint: 0, //是否展示消息中心红点
    //模型code
    currenBigModel: {
      modelName: "",
      modelCode: "",
    },
    // 不同场景发送参数
    sceneSendParams: {},
    // 当前菜单code
    currentMenuCode: "employee-train",
    currentMenu: {},
    commonData: {},
    pptContent: "",
    // 喜报图片模版编辑数据
    xibaoTemplateData: {},
    // 喜报、文生图 是否编辑状态
    generateEditType: 0, //新增：0，编辑：1
    distanceToBottom: 0, // 滚动距离底部高度
    homeCardTabIndex: 0, // 首页卡片tab下标
    showDistanceToBottom: false,
    showKnowledgeSource: false, //知识库来源弹窗
    // 杭小助消息滚动容器
    hxzMsgScrollContainer: null,
    allModelList: [
      {
        text: "通义千问",
        value: "0001",
        desc: "适合大部分任务",
        modelType: "qwen2.0",
      },
      {
        text: "通义千问-思考版",
        value: "0003",
        desc: "适合大部分推理任务",
        modelType: "qwen3.0",
      },
      {
        text: "DeepSeek-R1",
        value: "0002",
        desc: "复杂推理，深度思考",
        modelType: "DeepSeek",
      },
    ],
  }),

  persist: {
    key: "commonParams",
    pick: ["questionList", "channelCode", "commonData", "xibaoTemplateData", "allModelList"],
  },
});
