import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listUidsByConversation, msgPushUsers, searchOperList } from '@/apis/agent'

/**
 * 排查名单推送弹窗逻辑（单一职责）：
 * - 加载当前会话下的可推送排查名单列表
 * - 远程搜索操作员、维护已选操作员标签并执行推送
 */
export function useTaskPushDialog(props) {
  const conversationList = ref([])
  const pushDialogVisible = ref(false)
  const formSearch = ref({ operNo: '' })
  const searchOption = ref([])
  const selectedTags = ref([])
  const pushTableRef = ref(null)

  async function getlistUidsData() {
    if (!props.id) {
      return
    }
    try {
      const res = await listUidsByConversation({ conversationId: props.id })
      conversationList.value = res?.result || []
    } catch (e) {
      conversationList.value = []
    }
  }

  function onOperSelect(operNo) {
    if (!operNo) {
      return
    }
    const item = searchOption.value.find((v) => v.operNo === operNo)
    if (item && !selectedTags.value.some((t) => t.operNo === operNo)) {
      selectedTags.value.push({
        operNo: item.operNo,
        label: `${item.operName}-${item.operNo}`
      })
    }
    formSearch.value.operNo = ''
  }

  function removeTag(operNo) {
    selectedTags.value = selectedTags.value.filter((t) => t.operNo !== operNo)
  }

  function remoteMethod(query) {
    if (query !== '') {
      searchOperList({ keyword: query }).then((res) => {
        searchOption.value = res.success ? res.result : []
      })
    } else {
      searchOption.value = []
    }
  }

  function handlePushConfirm() {
    const selectedRows = pushTableRef.value?.getSelectionRows() || []
    if (selectedRows.length !== 1) {
      ElMessage.warning('请选择一个名单推送')
      return
    }
    const operNos = selectedTags.value.map((t) => t.operNo)
    if (!operNos.length) {
      ElMessage.warning('请选择操作员')
      return
    }
    const row = selectedRows[0]
    msgPushUsers({ uid: row.uid, title: row.title, operNos }).then((res) => {
      if (res.success) {
        ElMessage.success('推送成功')
        selectedTags.value = []
        pushDialogVisible.value = false
      }
    })
  }

  onMounted(() => {
    getlistUidsData()
  })

  watch(
    () => props.id,
    () => {
      getlistUidsData()
    }
  )

  return {
    conversationList,
    pushDialogVisible,
    formSearch,
    searchOption,
    selectedTags,
    pushTableRef,
    getlistUidsData,
    onOperSelect,
    removeTag,
    remoteMethod,
    handlePushConfirm
  }
}
