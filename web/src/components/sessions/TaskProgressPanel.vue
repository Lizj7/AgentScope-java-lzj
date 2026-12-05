<script setup>
import { computed,ref, watch, onMounted, onUnmounted } from 'vue'
import UiIcon from '../common/UiIcon.vue'
import MarkdownContent from '../common/MarkdownContent.vue'
import { formatTime, latestStageResults, stageLabel } from '@/utils/display'
import { 
  listUidsByConversation,
  exportCustomers,
  msgPushUsers,
  searchOperList 
} from "@/apis/agent";
import { Loading } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';
const props = defineProps({ 
    task: { 
      type: Object, 
      required: true 
    },
    toolNameMap: {
      type: Object,
      default: () => ({})
    },
    stageNameMap:{
      type: Object,
      default: () => ({})
    },
    id:{
      type:String
    },
    collapsed: {
      type: Boolean,
      default: false
    }
})
const emit = defineEmits(['toggle-collapse'])
const activeStageCode = ref(null);
const conversationList = ref([])
const pushDialogVisible = ref(false)
const formSearch = ref({ operNo: '' })
const searchOption = ref([])
const selectedTags = ref([])
const pushTableRef = ref(null)

const doneStatuses = [
  'succeeded',
  'failed',
  'stopped',
  'interrupted'
]

const elapsedDisplay = ref('')
const startTime = ref(null)

const formatElapsed = (ms) => {
  const totalSec = Math.floor(Math.max(0, ms) / 1000)
  const h = Math.floor(totalSec / 3600)
  const m = Math.floor((totalSec % 3600) / 60)
  const s = totalSec % 60
  const pad = (n) => String(n).padStart(2, '0')
  return h > 0 ? `${pad(h)}h${pad(m)}m${pad(s)}s` : `${pad(m)}m${pad(s)}s`
}

const calcElapsed = () => {
  if (!startTime.value) {
    return ''
  }
  return formatElapsed(Date.now() - startTime.value)
}

const onOperSelect = (operNo) => {
  if (!operNo) {
    return
  }
  const item = searchOption.value.find((v) => v.operNo === operNo)
  if (item && !selectedTags.value.some((t) => t.operNo === operNo)) {
    selectedTags.value.push({ operNo: item.operNo, label: `${item.operName}-${item.operNo}` })
  }
  formSearch.value.operNo = ''
}

const removeTag = (operNo) => {
  selectedTags.value = selectedTags.value.filter((t) => t.operNo !== operNo)
}

const getOperByQuery = (keyword) => {
  searchOperList({ keyword }).then((res) => {
    if (res.success) {
      searchOption.value = res.result;
    } else {
      searchOption.value = [];
    }
  });
};

const remoteMethod = (query) => {
  if (query !== "") {
    getOperByQuery(query);
  } else {
    searchOption.value = [];
  }
};

//
const handlePushConfirm = () => {
  const selectedRows = pushTableRef.value?.getSelectionRows() || []
  if (selectedRows.length !== 1) {
    ElMessage.warning('请选择一个名单推送');
    return
  }
  const operNos = selectedTags.value.map((t) => t.operNo)
  if (!operNos.length) {
    ElMessage.warning('请选择操作员');
    return
  }
  const row = selectedRows[0]
  msgPushUsers({
    uid: row.uid,
    title: row.title,
    operNos
  }).then((res) => {
    if (res.success) {
      ElMessage.success("推送成功");
      selectedTags.value = []
      pushDialogVisible.value = false
    }
  })
};
const labels = { 
  succeeded: '已完成', 
  running: '分析中', 
  waiting_human: '待确认', 
  failed: '执行失败', 
  pending: '等待执行', 
  interrupted: '已中断',
  stopped:'已暂停',
  completed:'已完成', 
  success:'已完成' 
}
const stages = computed(() => {
  const results = latestStageResults(props.task.stageResults ?? []).map(item => ({
    code: item.stageCode, name: props.stageNameMap[item.stageCode] || item.stageName || stageLabel(item.stageCode),
    status: item.stageCode === props.task.currentStage ? props.task.status : item.status,
    summary: item.summary, time: item.createdAtStr,runId:item.runId
  }))
  // Show only stages observed in saved results and the current execution; SKILL owns the workflow.
  if (props.task.currentStage && !results.some(item => item.code === props.task.currentStage)) {
    results.push({ 
      code: props.task.currentStage, 
      name: props.stageNameMap[props.task.currentStage] || stageLabel(props.task.currentStage), 
      status: props.task.status
    })
  }
  return results
})
const tools = computed(() => {
  const calls = new Map()
  for (const event of props.task.events ?? []) {
    const payload = event.payloadJson ?? {}
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event.eventType)) {
      continue
    }
    const key = `${event.runId}:${payload.tool_call_id}`
    const call = calls.get(key) || { name: payload.tool_name || '工具调用', state: 'RUNNING' }
    if (payload.tool_name) {
      call.name = payload.tool_name
    }
    if (event.eventType === 'TOOL_RESULT_END') {
      call.state = payload.state
    }
    calls.set(key, call)
  }
  return [...calls.values()].slice(-8)
})
const toolLabel = state => ({ SUCCESS: '已完成', ERROR: '执行失败', INTERRUPTED: '已中断', DENIED: '未执行', RUNNING: props.task.status === 'running' ? '执行中' : '未记录完成结果' })[state] || state
const scrollToTarget = (stageCode,runId) => {
  activeStageCode.value = stageCode+runId;
  const targetElement = document.getElementById('stage-' + stageCode+runId);
  if (!targetElement) {
    console.warn(`未找到 ID 为 ${runId} 的元素，无法定位`);
    return;
  }

  targetElement.scrollIntoView({ 
    behavior: 'smooth', 
  });
};
const getlistUidsData = async () => {
  if(props.id){
    listUidsByConversation({
      conversationId: props.id
    }).then(res=>{
      if(res.result){
        conversationList.value = res.result || []
      }
    })
  }
};

const exportDataFun = (uid)=>{
  if(uid){
    exportCustomers({uid})
    .then(res=>{
      if (res.success) {
        console.log("导出成功");
      }
    })
  }
}

let elapsedTimer = null
const startElapsedTimer = () => {
  if (elapsedTimer) {
    return
  }
  elapsedDisplay.value = calcElapsed()
  elapsedTimer = setInterval(() => {
    elapsedDisplay.value = calcElapsed()
  }, 1000)
}

const stopElapsedTimer = () => {
  if (elapsedTimer) {
    clearInterval(elapsedTimer)
    elapsedTimer = null
  }
}

onMounted(() => {
  getlistUidsData()
});

onUnmounted(() => {
  stopElapsedTimer()
});

watch( () => props.task,
  (newTask, oldTask) => {
    const created = newTask?.createdAtStr || newTask?.createdAt
    if (created) {
      const ts = new Date(created).getTime()
      startTime.value = Number.isNaN(ts) ? null : ts
    } else {
      startTime.value = null
    }
    if (doneStatuses.includes(newTask?.status)) {
      if (['succeeded', 'stopped'].includes(newTask?.status) && oldTask?.status) {
        getlistUidsData()
      }
      const finished = newTask?.finishedAtStr || newTask?.finishedAt
      if (finished && startTime.value) {
        const endTs = new Date(finished).getTime()
        if (!Number.isNaN(endTs)) {
          elapsedDisplay.value = formatElapsed(endTs - startTime.value)
        }
      }
      stopElapsedTimer()
    } else {
      startElapsedTimer()
    }
  },
  {
    immediate: true,
    deep: true
  }
);

</script>

<template>
  <div class="task-progress-outer" :class="{ 'is-collapsed': collapsed }">
  <div class="task-progress-wrapper">
    <div class="task-progress-inner">
  <aside v-if="conversationList.length" class="task-progress-panel task-panel-top" aria-label="工作区">
    <div class="task-progress-title">
      工作区
      <button type="button" class="task-push-btn" @click="pushDialogVisible = true">推送</button>
    </div>
    <div class="task-progress-scroll">
      <article class="task-progress-stage task-tool-log">
        <div
          v-for="(item, index) in conversationList"
          :key="index"
          class="task-progress-txt"
          @click="exportDataFun(item.uid)"
        >
          <p :title="item.title + ' ' + item?.fileType"> {{ item.title }}.{{ item?.fileType }}</p>
        </div>
      </article>
    </div>
  </aside>
  <aside class="task-progress-panel task-panel-bottom" aria-label="任务进程" :style="{ maxHeight: conversationList.length ? '600px' : '100%' }">
    <div 
      class="task-progress-title"
    >
      任务进程
      <span class="task-status-info" :class="`is-${task.status}`">
        <span v-if="elapsedDisplay">耗时 {{ elapsedDisplay }}</span>
        <span>{{ labels[task.status] || task.status }}</span>
      </span>
    </div>
    <div class="task-progress-scroll">
      <p v-if="!stages.length && task.status === 'running'" class="empty compact task-analysis">
        <!-- <img
          v-if="task.status === 'running'"
          src="@/assets/images/modules/agent/analysis.svg"
          alt=""
        />  -->
        <el-icon class="is-loading" :size="20">
          <Loading />
        </el-icon>
        <span>正在准备分析...</span>
        <!-- {{ task.status === 'running' ? '正在准备分析…' : '尚无阶段执行记录' }} -->
      </p>
      <article v-for="stage in stages" 
        :id="'stage-'+ stage.code + stage.runId" 
        :key="stage.code" 
        class="task-progress-stage"  
        :class="[
          stage.status, 
          { 'is-active': activeStageCode === stage.code +stage.runId } 
        ]" 
        @click="scrollToTarget(stage.code,stage.runId)"
      >
        <header><UiIcon name="spark" /><strong>{{ stage.name }}</strong><span>{{ labels[stage.status] || stage.status }}</span></header>
        <time v-if="stage.time">记录时间：{{ stage.time }}</time>
        <div class="task-progress-node">
          <i />
          <div class="task-progress-node-body">
            <MarkdownContent v-if="stage.summary" class="task-progress-summary-md" :content="stage.summary" />
            <p v-else>{{ stage.status === 'waiting_human' ? '等待人工确认后继续分析' : stage.status === 'running' ? '正在执行当前阶段' : labels[stage.status] || stage.status }}</p>
            <small v-if="stage.status === 'waiting_human'">请在左侧确认排查范围</small>
          </div>
        </div>
      </article>
    </div>
  </aside>
    </div>
  </div>
  </div>
  <el-dialog v-model="pushDialogVisible" title="推送" width="600px" append-to-body draggable>
    <div style="display: flex; align-items: center; margin-bottom: 12px">
      <label style="margin-right: 5px">操作员：</label>
      <HzSelect
        v-model="formSearch.operNo"
        style="width: 300px"
        placeholder="请输入操作员或编号"
        remote
        filterable
        clearable
        :remote-method="remoteMethod"
        @change="onOperSelect"
      >
        <HzOption
          v-for="v in searchOption"
          :key="v.operNo"
          :label="v.operName + '-' + v.operNo"
          :value="v.operNo"
        />
      </HzSelect>
    </div>
    <div v-if="selectedTags.length" style="margin-bottom: 12px; display: flex; flex-wrap: wrap; gap: 8px;">
      <el-tag
        v-for="tag in selectedTags"
        :key="tag.operNo"
        closable
        style="margin: 0 5px 3px 0"
        @close="removeTag(tag.operNo)"
      >
        {{ tag.label }}
      </el-tag>
    </div>
    <HzTable ref="pushTableRef" :data="conversationList" border style="width: 100%">
      <HzTableColumn type="selection" width="55" />
      <HzTableColumn prop="title" label="任务名称" />
    </HzTable>
    <template #footer>
      <div style="display: flex; justify-content: flex-end">
        <el-button @click="pushDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handlePushConfirm">确定</el-button>
      </div>
    </template>
  </el-dialog>
</template>
