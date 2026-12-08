import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  agentConversation,
  archiveConversation,
  unarchiveConversation,
  renameConversation
} from '@/apis/agent'

/**
 * 历史会话侧边栏数据与操作管理（单一职责）：
 * - 拉取历史会话列表、搜索防抖、Tab 切换、定时及可见性轮询
 * - 重命名、归档/还原、打开/新建会话与未读乐观清除
 */
export function useChatHistorySidebar({ props, route, agentStore }) {
  const loading = ref(false)
  const historyQuery = ref('')
  const isCollapse = ref(props.isClose)
  const { conversations, chatHistoryId, historyTab, historyRefreshTick } =
    storeToRefs(agentStore)

  let searchTimer = null
  let pollTimer = null
  let fetchSeq = 0

  async function fetchConversations(silent = false) {
    const seq = ++fetchSeq
    if (!silent) {
      loading.value = true
    }
    try {
      const params = {
        archived: historyTab.value === 'archived'
      }
      const kw = historyQuery.value.trim()
      if (kw) {
        params.keyword = kw
      }
      const data = await agentConversation(params)
      if (seq !== fetchSeq) {
        return
      }
      const list = Array.isArray(data?.result) ? data.result : []
      agentStore.setConversations(list)
    } catch (err) {
      // 静默轮询失败不打断用户当前操作
    } finally {
      if (seq === fetchSeq && !silent) {
        loading.value = false
      }
    }
  }

  function switchTab(tab) {
    if (historyTab.value === tab) {
      return
    }
    agentStore.setHistoryTab(tab)
    fetchConversations(false)
  }

  function newConversation() {
    agentStore.setIsNewChat(true)
    agentStore.setChatHistoryId('')
  }

  function open(item) {
    if (!item?.id) {
      return
    }
    if (item.hasUnreadResult || item.readStatus === 1) {
      agentStore.setConversations(
        conversations.value.map((c) =>
          c.id === item.id ? { ...c, readStatus: 0, hasUnreadResult: false } : c
        )
      )
    }
    if (chatHistoryId.value !== item.id) {
      agentStore.setMainLoad(true)
    }
    agentStore.setChatHistoryId(item.id)
  }

  async function handleRename(item) {
    try {
      const { value } = await ElMessageBox.prompt('请输入新的会话标题', '重命名对话', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputValue: item.title || '',
        inputValidator: (val) => {
          const trimmed = (val || '').trim()
          if (!trimmed) {
            return '标题不能为空'
          }
          if (trimmed.length > 120) {
            return '标题长度不能超过 120 字'
          }
          return true
        }
      })
      const newTitle = (value || '').trim()
      if (!newTitle || newTitle === item.title) {
        return
      }
      await renameConversation(item.id, newTitle)
      ElMessage.success('重命名成功')
      await fetchConversations(true)
    } catch (err) {
      // 用户取消弹窗忽略
    }
  }

  async function handleArchive(item) {
    try {
      await archiveConversation(item.id)
      ElMessage.success('已归档，可在“已归档”中随时还原')
      if (route.query?.conversation === item.id) {
        newConversation()
      }
      await fetchConversations(true)
    } catch (err) {
      ElMessage.error('归档失败')
    }
  }

  async function handleUnarchive(item) {
    try {
      await unarchiveConversation(item.id)
      ElMessage.success('已还原至全部对话')
      await fetchConversations(true)
    } catch (err) {
      ElMessage.error('还原失败')
    }
  }

  function handleVisibilityChange() {
    if (document.visibilityState === 'visible') {
      fetchConversations(true)
    }
  }

  watch(
    () => props.isClose,
    (newVal) => {
      isCollapse.value = newVal
    }
  )

  watch(historyQuery, () => {
    window.clearTimeout(searchTimer)
    searchTimer = window.setTimeout(() => {
      fetchConversations(false)
    }, 280)
  })

  watch(historyRefreshTick, () => {
    fetchConversations(true)
  })

  onMounted(() => {
    fetchConversations(false)
    pollTimer = window.setInterval(() => {
      if (document.visibilityState === 'visible' && !isCollapse.value) {
        fetchConversations(true)
      }
    }, 10000)
    document.addEventListener('visibilitychange', handleVisibilityChange)
  })

  onBeforeUnmount(() => {
    window.clearTimeout(searchTimer)
    window.clearInterval(pollTimer)
    document.removeEventListener('visibilitychange', handleVisibilityChange)
  })

  return {
    loading,
    historyQuery,
    isCollapse,
    conversations,
    historyTab,
    switchTab,
    newConversation,
    open,
    handleRename,
    handleArchive,
    handleUnarchive
  }
}
