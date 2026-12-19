import { ref } from 'vue';
import { searchOperList, sendPdfReportMail } from '@/pages/FS_riskagent/apis/agent';
import { getSelectLists } from '@/pages/FS_riskagent/apis/common';
import { alertMessage, modalConfirm } from '@/common/utils/toolJS/messageToast';

/**
 * 发送邮件报告逻辑（单一职责）：
 * - 模糊搜索收件人操作员列表
 * - 提交邮件发送请求（支持多文件、多收件人）
 */
export function useMailReport() {
  // 搜索关键词
  const operKeyword = ref('');
  // 搜索结果操作员列表
  const operList = ref([]);
  const operLoading = ref(false);
  // 已选中的操作员（跨搜索保持）
  const selectedOperMap = ref(new Map());
  // 发送邮件 loading
  const sending = ref(false);

  let searchTimer = null;

  /**
   * 模糊搜索操作员（防抖 300ms）
   */
  function searchOper(keyword) {
    operKeyword.value = keyword;
    if (searchTimer) clearTimeout(searchTimer);
    searchTimer = setTimeout(() => doSearch(), 300);
  }

  async function doSearch() {
    operLoading.value = true;
    try {
      const res = await searchOperList(operKeyword.value);
      console.log('res',res)
      const list = res?.result || [];
      operList.value = list.map((item) => ({
        operNo: item.operNo || item.id || '',
        operName: item.operName || item.name || item.operNo || item.id || '',
      }));
    } catch (err) {
      console.error('搜索操作员失败:', err);
      operList.value = [];
    } finally {
      operLoading.value = false;
    }
  }

  // 已选操作员列表（从 Map 中提取，响应式）
  const selectedOperList = ref([]);
  function refreshSelectedList() {
    selectedOperList.value = Array.from(selectedOperMap.value.values());
  }

  function toggleOper(oper) {
    if (selectedOperMap.value.has(oper.operNo)) {
      selectedOperMap.value.delete(oper.operNo);
    } else {
      selectedOperMap.value.set(oper.operNo, oper);
    }
    refreshSelectedList();
  }

  function removeOper(operNo) {
    selectedOperMap.value.delete(operNo);
    refreshSelectedList();
  }

  function isSelected(operNo) {
    return selectedOperMap.value.has(operNo);
  }

  function clearSelected() {
    selectedOperMap.value.clear();
    refreshSelectedList();
  }

  // 系统管理员操作员编号
  const adminOperNo = ref('');

  /**
   * 获取系统管理员邮箱操作员编号
   */
  async function fetchAdminOperNo() {
    const res = await getSelectLists({ topSorts: 'RISK_AGENT_ADMIN_OPER_NO' });
    const list = res.result?.RISK_AGENT_ADMIN_OPER_NO || [];
    adminOperNo.value = list.length > 0 ? list[0].sortNo : '';
  }

  // 错误码：发件人邮箱未配置
  const MAIL_ERROR_CODE_SENDER_NOT_CONFIGURED = 1000312;

  /**
   * 处理发件人邮箱未配置（错误码 1000312）的情况
   * 弹窗提示用户使用管理员邮箱重新发送
   * @param {Object} params - 原始发送参数
   * @returns {Promise<boolean>} 用户确认重发返回 true（由调用方重发），取消返回 false
   */
  async function handleSenderNotConfigured(params) {
    try {
      await modalConfirm({
        title: '提示',
        message: `发件人邮箱尚未配置。您可以前往PC端邮件管理页面配置发件人邮箱，或使用系统管理员邮箱账号（${adminOperNo.value}）作为发件人发送。`,
        confirmButtonText: '使用管理员邮箱发送',
        cancelButtonText: '取消',
      });
      // 用户点击"使用管理员邮箱发送"，以管理员身份重新发送
      sending.value = false;
      return sendMail(params, true);
    } catch {
      // 用户点击取消
      return false;
    }
  }

  /**
   * 发送报告邮件（支持单文件与多文件同封发送）
   * @param {Object} params - { conversationId, sessionId, fileName, fileNames, files, receiverOperList }
   * @param {boolean} useAdmin - 是否使用管理员邮箱发送
   * @returns {Promise<boolean>} 是否发送成功
   */
  async function sendMail(params, useAdmin = false) {
    sending.value = true;
    try {
      const reqData = {
        conversationId: params.conversationId,
        sessionId: params.sessionId,
        fileName: params.fileName,
        receiverOperList: params.receiverOperList,
      };
      if (Array.isArray(params.fileNames) && params.fileNames.length > 0) {
        reqData.fileNames = params.fileNames;
      }
      if (Array.isArray(params.files) && params.files.length > 0) {
        reqData.files = params.files;
      }
      // 使用管理员邮箱发送时，额外携带 sendOper 参数
      if (useAdmin && adminOperNo.value) {
        reqData.sendOper = adminOperNo.value;
      }
      await sendPdfReportMail(reqData);
      alertMessage('邮件发送成功');
      return true;
    } catch (err) {
      // 发件人邮箱未配置，提示使用管理员邮箱发送
      if (err?.errorCode === MAIL_ERROR_CODE_SENDER_NOT_CONFIGURED) {
        return handleSenderNotConfigured(params);
      }
      // 其他失败情况
      alertMessage(err?.message || '邮件发送失败');
      return false;
    } finally {
      sending.value = false;
    }
  }

  return {
    operKeyword,
    operList,
    operLoading,
    selectedOperList,
    searchOper,
    toggleOper,
    removeOper,
    isSelected,
    clearSelected,
    sending,
    sendMail,
    adminOperNo,
    fetchAdminOperNo,
  };
}
