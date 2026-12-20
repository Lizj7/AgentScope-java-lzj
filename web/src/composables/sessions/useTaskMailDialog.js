import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import useAppStore from '@/stores/base/app'
import useUserStore from '@/stores/base/user'
import { searchOperList, sendPdfReportMail } from '@/apis/agent'
import { getSelectLists } from '@/apis/common'
import {
  buildMailAttachmentPayload,
  getMailFileKey,
  selectDefaultMailFiles,
} from '@/utils/fileHelper'

/** 发件人邮箱配置缺失的错误码 */
const SENDER_CONFIG_ERROR_CODE = 1000312

/** 邮箱配置菜单标题关键词 */
const MAIL_MENU_TITLE = '邮件管理'

/** 从字典接口获取系统管理员操作员编号（RISK_AGENT_ADMIN_OPER_NO） */
async function fetchAdminOperNo() {
  const res = await getSelectLists({ topSorts: 'RISK_AGENT_ADMIN_OPER_NO' })
  const list = res?.RISK_AGENT_ADMIN_OPER_NO || []
  return list.length > 0 ? list[0].sortNo : ''
}

/**
 * 从菜单树中递归查找标题匹配的叶子菜单项
 * @param {Array} menus 菜单列表
 * @param {string} title 标题关键词
 * @returns {Object|null}
 */
function findMenuItem(menus, title) {
  if (!Array.isArray(menus)) {
    return null
  }
  for (const item of menus) {
    if (item.name && item.name.includes(title)) {
      return item
    }
    if (item.children && item.children.length > 0) {
      const found = findMenuItem(item.children, title)
      if (found) {
        return found
      }
    }
  }
  return null
}

/**
 * 发送报告邮件弹窗逻辑（单一职责）：
 * - 弹窗内展示可选工作区产物文件，支持多选并默认勾选 PDF 与 Excel
 * - 远程搜索操作员作为收件人，支持多选
 * - 选择文件 + 选择收件人后调用 sendPdfReportMail 同封发送多附件邮件
 */
export function useTaskMailDialog(props) {
  const router = useRouter()
  const appStore = useAppStore()
  const userStore = useUserStore()
  const mailDialogVisible = ref(false)
  const mailLoading = ref(false)

  // 当前选中的文件列表（多选）
  const selectedMailFiles = ref([])

  // 收件人远程搜索
  const mailOperOption = ref([])
  const selectedOperList = ref([])

  // 系统管理员操作员编号（打开弹窗时预加载，供重发和提示语使用）
  const adminOperNo = ref('')

  const selectedKeySet = computed(
    () => new Set(selectedMailFiles.value.map(getMailFileKey).filter(Boolean))
  )

  const selectableFileKeys = computed(() => {
    const seen = new Set()
    const keys = []
    for (const file of props.visibleFiles || []) {
      const key = getMailFileKey(file)
      if (key && !seen.has(key)) {
        seen.add(key)
        keys.push(key)
      }
    }
    return keys
  })

  const isAllMailFilesSelected = computed(
    () =>
      selectableFileKeys.value.length > 0 &&
      selectableFileKeys.value.every((key) => selectedKeySet.value.has(key))
  )

  const isMailFilesIndeterminate = computed(() => {
    const selectedCount = selectableFileKeys.value.filter((key) =>
      selectedKeySet.value.has(key)
    ).length
    return selectedCount > 0 && selectedCount < selectableFileKeys.value.length
  })

  /** 判断指定文件是否已被勾选 */
  function isMailFileSelected(file) {
    const key = getMailFileKey(file)
    return Boolean(key && selectedKeySet.value.has(key))
  }

  /** 切换单个文件的勾选状态 */
  function toggleMailFile(file) {
    const key = getMailFileKey(file)
    if (!key) {
      return
    }
    if (selectedKeySet.value.has(key)) {
      selectedMailFiles.value = selectedMailFiles.value.filter(
        (item) => getMailFileKey(item) !== key
      )
      return
    }
    selectedMailFiles.value = [...selectedMailFiles.value, file]
  }

  /** 切换全部可选文件的勾选状态 */
  function toggleAllMailFiles(checked) {
    if (!checked) {
      selectedMailFiles.value = []
      return
    }
    const seen = new Set()
    const all = []
    for (const file of props.visibleFiles || []) {
      const key = getMailFileKey(file)
      if (key && !seen.has(key)) {
        seen.add(key)
        all.push(file)
      }
    }
    selectedMailFiles.value = all
  }

  /** 打开邮件弹窗时重置收件人、默认勾选 PDF/Excel 并预加载管理员编号 */
  async function openMailDialog(initialFiles) {
    const sourceFiles = Array.isArray(initialFiles) ? initialFiles : props.visibleFiles
    selectedOperList.value = []
    mailOperOption.value = []
    selectedMailFiles.value = selectDefaultMailFiles(sourceFiles)
    mailDialogVisible.value = true
    // 预加载管理员操作员编号，避免后续重复调用接口
    adminOperNo.value = await fetchAdminOperNo()
  }

  // 弹窗打开期间文件列表刷新时：保留仍存在的已选项；若此前为空且刚加载出文件则应用默认勾选
  watch(
    () => props.visibleFiles,
    (newFiles, oldFiles) => {
      if (!mailDialogVisible.value) {
        return
      }
      const validKeys = new Set((newFiles || []).map(getMailFileKey).filter(Boolean))
      const kept = selectedMailFiles.value.filter((file) =>
        validKeys.has(getMailFileKey(file))
      )
      if (!kept.length && !(oldFiles || []).length && (newFiles || []).length) {
        selectedMailFiles.value = selectDefaultMailFiles(newFiles)
        return
      }
      selectedMailFiles.value = kept
    }
  )

  /** 远程搜索操作员（复用 searchOperList 接口） */
  function mailRemoteMethod(query) {
    if (query !== '') {
      searchOperList({ keyword: query }).then((res) => {
        mailOperOption.value = res.success ? res.result : []
      })
    } else {
      mailOperOption.value = []
    }
  }

  /** 构建发送邮件的基础请求参数（支持多附件与单文件字段兼容） */
  function buildMailPayload() {
    const fallbackSessionId = props.task?.sessionId || props.task?.id || ''
    const attachmentPayload = buildMailAttachmentPayload(
      selectedMailFiles.value,
      fallbackSessionId
    )
    return {
      conversationId: props.id,
      ...attachmentPayload,
      receiverOperList: selectedOperList.value,
    }
  }

  /** 发送成功后的统一处理：提示并关闭弹窗 */
  function handleSendSuccess() {
    ElMessage.success('邮件发送成功')
    mailDialogVisible.value = false
  }

  /** 展示发送失败错误信息（关闭已有提示后统一弹一条） */
  function showSendError(detail) {
    ElMessage.closeAll()
    ElMessage.error(detail || '发送失败')
  }

  /** 校验管理员编号是否已配置 */
  function checkAdminOperNo() {
    if (!adminOperNo.value) {
      ElMessage.error('未配置系统管理员操作员编号，无法重发')
      return false
    }
    return true
  }

  /** 从菜单树中查找邮件管理菜单项，未找到时提示并返回 null */
  function findMailManageMenu() {
    const menuItem = findMenuItem(appStore.menus, MAIL_MENU_TITLE)
    if (!menuItem) {
      ElMessage.warning('未找到邮件管理菜单，请联系系统管理员配置发件人邮箱')
      return null
    }
    return menuItem
  }

  /** 判断菜单是否为本地路由（path 以 / 开头且非完整 HTTP URL） */
  function isLocalMenuPath(menuItem) {
    return menuItem.path && menuItem.path.startsWith('/') && !menuItem.path.startsWith('http')
  }

  /** 构建外链 iframe 的 src 地址（开发环境补全 riskAgentWeb 前缀） */
  function buildIframeSrc(rawPath) {
    const { appName, token } = userStore.$state
    let path = rawPath
    if (process.env.NODE_ENV === 'development' && path && path.startsWith('/riskAgentWeb')) {
      path = process.env.VUE_APP_HWZ_ORIGIN + path
    }
    return path + (path.includes('?') ? '&' : '?') + `app=${appName}&&token=${token}`
  }

  /** 跳转到外链菜单页面：通过 HwzIframePage 嵌入 iframe */
  function navigateToIframeMenu(menuItem) {
    const src = buildIframeSrc(menuItem.path)
    // id 优先使用 routerName（与菜单 setIndex 逻辑一致）
    const iframeId = menuItem.routerName || String(menuItem.id)
    router.push({
      name: 'HwzIframePage',
      query: {
        title: menuItem.name,
        id: iframeId,
        src,
      },
    })
  }

  /**
   * 跳转到邮件管理菜单页面：
   * 本地路由直接 push，外链页面通过 HwzIframePage 嵌入跳转
   */
  async function navigateToMailManage() {
    const menuItem = findMailManageMenu()
    if (!menuItem) {
      return
    }

    mailDialogVisible.value = false

    if (isLocalMenuPath(menuItem)) {
      router.push(menuItem.path)
      return
    }

    navigateToIframeMenu(menuItem)
  }

  /** 使用系统管理员邮箱作为收件人重新发送 */
  async function retryWithAdminEmail(basePayload) {
    if (!checkAdminOperNo()) {
      return
    }
    mailLoading.value = true
    try {
      const res = await sendPdfReportMail({
        ...basePayload,
        sendOper: adminOperNo.value,
      })
      if (res.success) {
        handleSendSuccess()
      } else {
        showSendError(res.message)
      }
    } finally {
      mailLoading.value = false
    }
  }

  /**
   * 统一处理发送失败：
   * - 若 errorCode 为 1000312（发件人邮箱未配置），弹确认框让用户选择去配置或使用系统管理员邮箱重试
   * - 否则直接展示错误信息
   */
  async function handleSendFailure(res, basePayload) {    
    if (res?.errorCode === SENDER_CONFIG_ERROR_CODE) {
      ElMessage.closeAll()
      try {
        await ElMessageBox.confirm(
          `发件人邮箱尚未配置。您可以前往邮件管理页面配置发件人邮箱，或使用系统管理员邮箱账号（${adminOperNo.value}）作为发件人发送。`,
          '发件人邮箱未配置',
          {
            confirmButtonText: '使用管理员邮箱发送',
            cancelButtonText: '去配置邮箱',
            distinguishCancelAndClose: true,
            closeOnClickModal: false,
            type: 'warning',
          },
        )
        // 用户选择"使用管理员邮箱重发"
        await retryWithAdminEmail(basePayload)
      } catch (action) {
        // 用户点击"去配置邮箱"，跳转到邮件管理菜单页面
        if (action === 'cancel') {
          await navigateToMailManage()
        }
        // action === 'close' 时不做任何操作
      }
    } else {
      showSendError(res?.message)
    }
  }

  /** 调用发送邮件接口并处理成功/失败 */
  async function sendMail(payload) {
    const res = await sendPdfReportMail(payload)
    if (res.success) {
      handleSendSuccess()
    } else {
      await handleSendFailure(res, payload)
    }
  }

  /** 确认发送：调用接口发送选中文件的邮件 */
  async function handleMailConfirm() {
    mailLoading.value = true
    try {
      const payload = buildMailPayload()
      await sendMail(payload)
    } finally {
      mailLoading.value = false
    }
  }

  return {
    mailDialogVisible,
    mailLoading,
    selectedMailFiles,
    isAllMailFilesSelected,
    isMailFilesIndeterminate,
    isMailFileSelected,
    toggleMailFile,
    toggleAllMailFiles,
    mailOperOption,
    selectedOperList,
    openMailDialog,
    mailRemoteMethod,
    handleMailConfirm,
  }
}
