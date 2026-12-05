<template>
  <aside class="chat-history" aria-label="聊天历史">
        <div class="chat-history-heading">
          <img
            class="agent-task-img"
            src="@/assets/images/modules/agent/history.svg"
            alt=""
          />
          <strong v-if="!isCollapse">对话历史</strong
          >
          <el-icon 
            v-if="!isCollapse" 
            size="18px"
            @click="newConversation"
          >
            <Plus />
          </el-icon>
        </div>
        <div v-if="!isCollapse" class="history-search">
          <HzInput
            v-model="historyQuery"
            placeholder="搜索对话"
            aria-label="搜索聊天历史"
          >
            <template #prefix>
              <el-icon class="el-input__icon"> <Search /></el-icon>
            </template>
          </HzInput>
        </div>

        <div v-if="!isCollapse" class="empty-state-container">
          <p class="form-hint">{{ emptyMessage }}</p>
        </div>
        <div v-if="!isCollapse" class="chat-history-list">
          <li
            v-for="item in history"
            :key="item.id"
            class="chat-history-item"
            :class="{ active: route.query?.conversation === item.id }"
            type="button"
            :disabled="busy"
            :title="item.title"
            @click="open(item.id)"
          >
            <span>{{ item.title }}</span>
          </li>
        </div>
      </aside>
</template>

<script setup>
import { computed, ref, watch,onMounted } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import useAgentStore from "@/stores/base/agent";
import { agentConversation } from "@/apis/agent";

const props = defineProps({
  isClose: Boolean
});

const route = useRoute();
const loading = ref(false)
const localQuery = ref('');
const historyQuery = ref("");
const agentStore = useAgentStore();
const isCollapse = ref(props.isClose);
const { conversations, chatHistoryId } = storeToRefs(agentStore);
const history = computed(() =>
  conversations.value.filter((item) =>
    (item.title || "").toLowerCase().includes(historyQuery.value.toLowerCase())
  )
);
function newConversation() {
  agentStore.setIsNewChat(true);
  agentStore.setChatHistoryId();
}

function open(id) {
  if(chatHistoryId.value !== id){
    agentStore.setMainLoad(true);
  }
  agentStore.setChatHistoryId(id);
}

watch(
  () => props.isClose,
  (newVal) => {
    isCollapse.value = newVal;
  },
);

onMounted(async () => {
  loading.value = true
  try{
    const data = await agentConversation();
    if (data.result.length > 0) {
      agentStore.setConversations(data.result);
    }else{
      agentStore.setConversations([]);
    } 
    loading.value = false
  }catch(err){
    console.log(err);
  }
  })

</script>
<style scoped lang="scss">

.chat-history {
  height: 100%;
  padding: 12px 0;
  font-size: 13px;
}

.chat-history-heading {
  display: flex;
  align-items: center;
  padding: 10px 12px;
  color: #34465e;
  background: #ffffff90;
  border-radius: 7px;
  line-height: 0;
}
.history-search{
  padding: 5px 12px;
  line-height: 0;
}
.history-search :deep(.el-input__wrapper){
  justify-content:space-between;
}
.chat-history-heading strong {
  margin-left: 8px;
  font-weight: 500;
}

.chat-history-heading>.el-icon {
  width: 20px;
  height: 20px;
  display: grid;
  place-items: center;
  margin-left: auto;
  padding: 0;
  border: 0;
  background: none;
  color: #607591;
  cursor: pointer;
}
.chat-history .form-hint {
  padding: 0 12px;
}

.chat-history-list {
  height: 21vh;
  overflow-y: auto;
}

.chat-history-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  min-width: 0;
  padding: 12px 13px 12px 26px;
  border: 0;
  border-radius: 7px;
  color: #7a8798;
  background: transparent;
  text-align: left;
  font-size: 13px;
  cursor: pointer;
  line-height: 1;
}

.chat-history-item span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-history-item .ui-icon {
  width: 12px;
  height: 12px;
  margin-left: auto;
}

.chat-history-item.active {
  color: #34465e;
  background: #eaf1f6;
}

.chat-history-item:hover {
  background: #edf5fc;
}
</style>