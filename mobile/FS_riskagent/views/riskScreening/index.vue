<template>
  <PageLayout>
    <template #header>
      <FSHeaderTagBar
        :titleText="$route.query.title"
        :leftIcon="true"
        :rightIcon="baseImage1"
        :iconWidth="35"
        :iconHeight="35"
        @clickEvent="onRightClick"
      />
    </template>
    <div class="risk-screening-page">
      <!-- 页面内容 -->
      <div class="chat-messages">
        <img :src="znt" class="logo"/>
        <p class="help">你好，有什么可以帮你?</p>
        <p class="introduce-text">从一个问题开始，<br/>让复杂的信息变成清晰的行动。</p>
        <p class="try">试着问我</p>
        <div class="qustion-list">
            <div class="qustion-l">
                <p class="qustion-title">分析一则舆情事件</p>
                <p class="qustion-title2">从事件线索到关联企业排查</p>
                <div class="qustion-list-item">
                    <!-- 左列：前3个 -->
                    <div class="qustion-list-col">
                        <div
                            v-for="(item, index) in hotTopics.slice(0, 3)"
                            :key="item.value"
                            class="qustion-item"
                            @click="onHotTopicClick(item)"
                        >
                            <div class="index">{{ index + 1 }}</div>
                            <div class="question-content">{{ item.name }}</div>
                        </div>
                    </div>
                    <!-- 右列：后3个 -->
                    <div class="qustion-list-col">
                        <div
                            v-for="(item, index) in hotTopics.slice(3, 6)"
                            :key="item.value"
                            class="qustion-item"
                            @click="onHotTopicClick(item)"
                        >
                            <div class="index">{{ index + 4 }}</div>
                            <div class="question-content">{{ item.name }}</div>
                        </div>
                    </div>
                </div>
            </div>
            <!-- <div class="qustion-r">
                <div class="qustion-r-t">
                    <p class="qustion-title">梳理风险传导思路</p>
                    <p class="qustion-title3">把复杂关系讲清楚</p>
                    <div class="go">去体验</div>
                </div>
                <div class="qustion-r-b">
                    <p class="qustion-title">解读分析报告</p>
                    <p class="qustion-title3">快速提炼重点与待核实事项</p>
                    <div class="go">去体验</div>
                </div>
            </div> -->
        </div>
      </div>
        <ChatBottomBar
            :isWebActive="isWebActive"
            tips="主智能体自由对话 · 复杂排查自动调度子智能体"
            @toggleWebSearch="toggleState"
        >
          <template #agent-select>
            <PopoverIndex
                ref="popoverIndexRef"
                :showText="true"
                clearable
                @handleModelClick="onAgentSelect"
                :allModelList="allAgentSelect"
                :currenBigModel="currentAgent"
                :icon="znticon"
            />
          </template>
          <template #input>
            <ChatInputBar
                ref="chatInputBarRef"
                v-model="inputText"
                :isReply="isSending"
                :streamStatus="isSending"
                :placeholder="placeholder || '输入问题，主智能体将自动回答或调度分析'"
                :agentSelected="!!currentAgent.modelCode"
                @handleSend="handleSendMsg"
                @handleStopChat="handleStopMsg"
                @handleModelClick="onModelSelect"
                @selectImage="onSelectImage"
            />
          </template>
        </ChatBottomBar>
    </div>
    <!-- 右侧弹窗 -->
    <RightPopup
      v-model="rightPopupShow"
      :historyList="historyList"
      :activeTab="historyTab"
      :loading="historyLoading"
      @tab-change="(tab) => loadHistoryList(tab, searchKeyword)"
      @search="(kw) => loadHistoryList(historyTab, kw)"
      @archive="handleArchive"
      @unarchive="handleUnarchive"
      @rename="({ item, title }) => handleRename(item, title)"
    />
  </PageLayout>
</template>
<script setup>
import { ref, onMounted } from "vue";
import { storeToRefs } from "pinia";
import useAgentStore from "@/pages/FS_riskagent/store/agent";
import znticon from "@/pages/FS_riskagent/assets/znticon.svg";
import znt from "@/pages/FS_riskagent/assets/znt.svg";
import baseImage1 from "@/pages/FS_riskagent/assets/history.svg";
import PageLayout from "@/pages/FS_riskagent/component/PageLayout.vue";
import FSHeaderTagBar from "@/pages/FS_riskagent/component/FSHeaderTagBar/index.vue";
import RightPopup from "./component/RightPopup.vue";
import PopoverIndex from "@/pages/FS_riskagent/component/PopoverIndex.vue";
import ChatInputBar from "@/pages/FS_riskagent/component/ChatInputBar/index.vue";
import ChatBottomBar from "@/pages/FS_riskagent/component/Common/ChatBottomBar.vue";
import { useWebSearch } from "@/pages/FS_riskagent/composables/riskScreening/useWebSearch";
import { useModelSelect } from "@/pages/FS_riskagent/composables/riskScreening/useModelSelect";
import { useImageSelect } from "@/pages/FS_riskagent/composables/riskScreening/useImageSelect";
import { useHotTopics } from "@/pages/FS_riskagent/composables/riskScreening/useHotTopics";
import { useHistory } from "@/pages/FS_riskagent/composables/riskScreening/useHistory";
import { useConversation } from "@/pages/FS_riskagent/composables/riskScreening/useConversation";

const popoverIndexRef = ref(null);
const chatInputBarRef = ref(null);
const inputText = ref("");
const placeholder = ref("");

const allAgentSelect = ref([]);

const agentStore = useAgentStore();
const { agentSelectList } = storeToRefs(agentStore);

// 联网搜索开关
const { isWebActive, toggleState } = useWebSearch();
// 模型与智能体选择
const { currenBigModel, currentAgent, onModelSelect, onAgentSelect } = useModelSelect();
// 图片选择
const { selectedImages, onSelectImage } = useImageSelect();
// 热点话题加载与点击填入输入框
const { hotTopics, loadHotTopics, onHotTopicClick } = useHotTopics(inputText, chatInputBarRef);
// 对话历史列表与右侧弹窗（含未读红点、归档/还原、重命名）
const {
  rightPopupShow,
  historyList,
  historyTab,
  searchKeyword,
  historyLoading,
  loadHistoryList,
  onRightClick,
  handleArchive,
  handleUnarchive,
  handleRename,
} = useHistory();
// 对话发送、会话创建与停止
const { isSending, handleSendMsg, handleStopMsg } = useConversation({
  currenBigModel,
  currentAgent,
  isWebActive,
  inputText,
  chatInputBarRef,
});

onMounted(async () => {
  loadHistoryList();
  // 确保缓存数据已加载（首次进入时 App.vue 可能尚未完成加载）
  await agentStore.loadAgentDataOnce();
  allAgentSelect.value = agentSelectList.value;
  loadHotTopics();
});
</script>
<style scoped lang="scss">
.page-layout{
    background: url('@/pages/FS_riskagent/assets/zntbg.png') top center no-repeat;
    background-size: cover;
}
.risk-screening-page{
    height: 100%;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    padding: 0 24px;
    /* 全局禁止长按选中文字/弹出系统菜单 */
    user-select: none;
    -webkit-user-select: none;
    -webkit-touch-callout: none;
    /* 穿透子组件，确保 iOS 上所有元素都禁止长按选中和系统菜单 */
    :deep(*) {
      user-select: none;
      -webkit-user-select: none;
      -webkit-touch-callout: none;
    }
    /* 输入框需要保持可选中，否则影响光标定位和编辑 */
    :deep(.input-textarea),
    :deep(.input-textarea *) {
      user-select: text;
      -webkit-user-select: text;
      -webkit-touch-callout: none;
    }
    .chat-messages {
        flex: 1;
        overflow-y: auto;
    }
    .logo{
        width:120px;
        height: 120px;
        margin: 100px auto 42px; 
        display: block; 
    }
    .help{
        font-size: 36px;
        color: rgba(0,0,0,0.88);
        text-align: center;
        line-height: 42px;
        font-weight: 600;
    }
    .introduce-text{
        font-size: 24px;
        color: #666;
        letter-spacing: 0;
        text-align: center;
        line-height: 40px;
        font-weight: 200;
    }
    .try{
        font-size: 20px;
        color: #666;
        font-weight: 200;
        padding-top:106px;
    }
    .qustion-list{
        display: flex;
        flex-direction: row;
        .qustion-title{
            font-size: 28px;
            color: rgba(0,0,0,0.88);
            font-weight: 500;
            margin:0;
        }
        .qustion-title2{
            margin:12px 0;
            font-size: 24px;
            color: #999;
            font-weight: 200;
            line-height: 32px;
        }
        .qustion-title3{
            margin:5px 0 10px 0;
            font-size: 20px;
            color: #999;
            font-weight: 200;
        }
        .qustion-l{
            background: url('@/pages/FS_riskagent/assets/card1.svg') 100% 100%;
            background-size: cover;
            width: 100%;
            padding:24px 32px;
            .qustion-list-item{
                display: flex;
                gap: 16px;
                .qustion-list-col{
                    flex: 1;
                    min-width: 0;
                    display: flex;
                    flex-direction: column;
                }
            }
            .qustion-item{
                width: 100%;
                min-width: 0;
                height:56px;
                font-size:24px;
                line-height: 56px;
                background: rgba(255,255,255,0.75);
                border: 1px solid rgba(255,255,255,1);
                border-radius: 16px;
                position:relative;
                display: flex;
                margin-bottom:16px;
                .index{
                    padding:0 16px;
                }
                .question-content{
                    flex: 1;
                    overflow:hidden;
                    white-space:nowrap;
                    text-overflow:ellipsis;
                    padding-right: 40px;
                }
            }
            // 两两一组颜色：第1、2项
            .qustion-item:nth-child(1) .index,
            .qustion-item:nth-child(2) .index{
                color:#F93A4A
            }
            // 第3、4项（右列第1个对应全局第4个，但每列独立计数，所以左列第3个和右列第1个）
            .qustion-item:nth-child(3) .index{
                color:#FF6565
            }
            // 右列第1个（即全局第4个）颜色与第3个一组
            .qustion-list-col:nth-child(2) .qustion-item:nth-child(1) .index{
                color:#FF6565
            }
            // 右列第2、3个（全局第5、6个）一组
            .qustion-list-col:nth-child(2) .qustion-item:nth-child(2) .index,
            .qustion-list-col:nth-child(2) .qustion-item:nth-child(3) .index{
                color:#FF8F1F
            }
            .qustion-item:after{
                content:'';
                position:absolute;
                background: url('@/pages/FS_riskagent/assets/arrow-r.svg') 100% 100%;    
                background-size: cover;
                width:24px;
                height:24px;
                top:50%;
                margin-top:-12px;
                right:16px;
            }
        }
        .qustion-r{
            width:294px;
            margin-left:24px;
            display: flex;
            flex-direction: column;
            .qustion-r-t{
                height: 164px;
                background: url('@/pages/FS_riskagent/assets/card2.svg') 100% 100%;
                background-size: cover;
                padding:24px;
            }
            .qustion-r-b{
                margin-top:24px;
                height: 164px;
                background: url('@/pages/FS_riskagent/assets/card3.svg') 100% 100%;
                background-size: cover;
                padding:24px;
            }
            .go{
                background: #FFFFFF;
                border: 1px solid rgba(255,255,255,1);
                border-radius: 20px;
                width:108px;
                height:40px;
                text-align: center;
                font-size: 20px;
                color: #333333;
                letter-spacing: 0;
                line-height: 40px;
                font-weight: 400;
            }
        }
    }
}
</style>