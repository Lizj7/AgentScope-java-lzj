import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { v4 as uuidv4 } from 'uuid';
import { conversationsPost } from '@/pages/FS_riskagent/router/api';

/**
 * 对话发送与会话创建
 * @param {Object} options
 * @param {import('vue').Ref} options.currenBigModel - 当前选中的模型
 * @param {import('vue').Ref} options.currentAgent - 当前选中的智能体
 * @param {import('vue').Ref} options.isWebActive - 联网搜索开关
 * @param {import('vue').Ref} options.inputText - 输入框文本
 * @param {import('vue').Ref} options.chatInputBarRef - ChatInputBar 组件实例
 */
export function useConversation({ currenBigModel, currentAgent, isWebActive, inputText, chatInputBarRef }) {
  const router = useRouter();
  const isSending = ref(false);

  const handleSendMsg = () => {
    isSending.value = true;
    conversationsPost({ modelName: currenBigModel.value.modelName }).then((res) => {
      const chatId = res.id || '';
      const uploadedImage = chatInputBarRef.value?.getImages() || '';
      const selectedAgentCode = currentAgent.value?.modelCode || '';
      const params = {
        conversation: chatId,
        content: uploadedImage && !inputText.value.trim() ? '' : inputText.value,
        modelName: currenBigModel.value.modelName,
        webSearchEnabled: selectedAgentCode ? false : isWebActive.value,
        agentId: selectedAgentCode,
        requestId: uuidv4(),
        isNewChat: true,
        images: uploadedImage,
      };
      isSending.value = false;
      router.push({ path: '/FS_riskagent/riskTaskPage', query: params });
    }).catch(() => {
      isSending.value = false;
    });
  };

  // 停止发送（中止请求）
  const handleStopMsg = () => {
    isSending.value = false;
  };

  return { isSending, handleSendMsg, handleStopMsg };
}
