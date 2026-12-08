import { ref, nextTick } from 'vue';
import { storeToRefs } from 'pinia';
import useAgentStore from '@/pages/FS_riskagent/store/agent';

/**
 * @param {import('vue').Ref} inputText - 父组件的输入框文本 ref
 * @param {import('vue').Ref} chatInputBarRef - ChatInputBar 组件实例 ref
 */
export function useHotTopics(inputText, chatInputBarRef) {
  const agentStore = useAgentStore();
  const { hotTopicsData } = storeToRefs(agentStore);
  const hotTopics = ref([]);

  const loadHotTopics = () => {
    hotTopics.value = hotTopicsData.value;
  };

  // 点击热点话题，将内容填入输入框并聚焦
  const onHotTopicClick = (item) => {
    if (!item || !item.name) return;
    inputText.value = item.name;
    nextTick(() => {
      chatInputBarRef.value && chatInputBarRef.value.focusInput();
    });
  };

  return { hotTopics, loadHotTopics, onHotTopicClick };
}
