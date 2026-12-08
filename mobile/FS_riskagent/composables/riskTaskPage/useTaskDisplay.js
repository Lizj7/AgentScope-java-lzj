import { latestStageResults, stageLabel } from '@/pages/FS_riskagent/utils/display';
import { taskScreeningGetId } from '@/pages/FS_riskagent/utils/task-results';

const TOTAL_STAGES = 5;

const STATUS_TEXT_MAP = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
  waiting_human: '待确认',
  failed: '执行失败',
  pending: '等待执行',
  interrupted: '已中断',
  stopped: '已暂停',
  cancelled: '已取消',
  completed: '已完成',
  success: '已完成',
};

const STEP_STATUS_MAP = {
  queued: 'wait',
  succeeded: 'success',
  completed: 'success',
  success: 'success',
  running: 'process',
  failed: 'error',
  interrupted: 'error',
  waiting_human: 'process',
  pending: 'wait',
  stopped: 'wait',
  cancelled: 'wait',
};

/**
 * 提取单条消息关联的全部子任务（兼容主-子架构 tasks[] 与历史单任务 task）
 * @param {Object} message
 * @returns {Array<Object>}
 */
export function extractMessageTasks(message) {
  if (!message) return [];
  if (Array.isArray(message.tasks) && message.tasks.length > 0) {
    return message.tasks;
  }
  return message.task ? [message.task] : [];
}

/**
 * 获取单个子任务对应的排查名单 uid
 * @param {Object} task
 * @returns {string}
 */
export function getTaskScreeningUid(task) {
  return taskScreeningGetId(task) || '';
}

/**
 * 格式化文件大小
 * @param {number} bytes
 * @returns {string}
 */
export function formatFileSize(bytes) {
  if (!bytes || bytes <= 0) return '';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function parseDateSafe(value) {
  if (!value) return NaN;
  if (typeof value === 'string' && value.includes(' ') && !value.includes('T')) {
    return new Date(value.replace(' ', 'T')).getTime();
  }
  return new Date(value).getTime();
}

/** 将阶段状态中的 completed / success 统一归一化为 succeeded，避免已完成阶段样式回退置灰 */
export function normalizeStageStatus(status) {
  if (status === 'completed' || status === 'success') {
    return 'succeeded';
  }
  return status;
}

/** 提取 HH:mm:ss 紧凑时间 */
export function formatShortTime(tsStr) {
  if (!tsStr) return '';
  const match = String(tsStr).match(/\b(\d{2}:\d{2}:\d{2})\b/);
  return match ? match[1] : String(tsStr);
}

/** 判断滚动容器是否接近底部（用于自动滚底与手动上滑暂停） */
export function isNearBottom(el, threshold = 48) {
  if (!el) return true;
  return el.scrollHeight - el.scrollTop - el.clientHeight <= threshold;
}

/**
 * 构建子任务完整阶段列表（含已落库阶段 + 尚未落库的当前运行阶段），统一归一化状态
 */
export function buildTaskStages(task, stageNameMap = {}) {
  if (!task) return [];
  const list = latestStageResults(task.stageResults ?? []).map((item) => {
    const isCurrent = item.stageCode === task.currentStage;
    const rawStatus = isCurrent ? task.status : item.status;
    return {
      code: item.stageCode,
      name: stageNameMap[item.stageCode] || item.stageName || stageLabel(item.stageCode),
      status: normalizeStageStatus(rawStatus),
      summary: item.summary || '',
      time: formatShortTime(item.createdAtStr),
      raw: item,
    };
  });
  if (task.currentStage && !list.some((item) => item.code === task.currentStage)) {
    list.push({
      code: task.currentStage,
      name: stageNameMap[task.currentStage] || stageLabel(task.currentStage),
      status: normalizeStageStatus(task.status),
      summary: '',
      time: '',
      raw: null,
    });
  }
  return list;
}

/** 派生模型思考过程标题栏的实时加载文案 */
export function getCotLiveStatusText(task, cotBlocks = []) {
  if (task?.status !== 'running') {
    return '';
  }
  const latest = cotBlocks[cotBlocks.length - 1];
  if (latest?.isThinking) {
    return '模型正在深度推理…';
  }
  return '模型正在思考分析中…';
}

export function useTaskDisplay() {
  // 阶段状态文案映射
  const statusText = (status) => STATUS_TEXT_MAP[status] || status || '--';

  // el-step 的 status 映射：根据 statusText 枚举完整覆盖
  const stepStatus = (status) => STEP_STATUS_MAP[status] || 'wait';

  // 已完成阶段数量
  const completedStageCount = (task) => {
    if (!task) return 0;
    const completedCodes = new Set(
      (task.stageResults ?? [])
        .filter((item) => ['succeeded', 'completed', 'success'].includes(item.status))
        .map((item) => item.stageCode)
    );
    return completedCodes.size;
  };

  // 根据已完成阶段数量展示进度条状态，不依赖固定 stageCode
  const progressStages = (task) => {
    const doneCount = completedStageCount(task);
    // 任务整体成功时全部标记为完成
    const allDone = task && ['succeeded', 'completed', 'success'].includes(task.status);
    const finalDoneCount = allDone ? TOTAL_STAGES : doneCount;
    return Array.from({ length: TOTAL_STAGES }, (_, idx) => ({
      done: idx < finalDoneCount,
    }));
  };

  // 格式化用时：兼容 startedAtStr/createdAtStr 与 finishedAtStr
  const formatDuration = (task) => {
    if (!task) return '--';
    if (task.status === 'queued') return '等待排队';
    const startRaw = task.startedAtStr || task.startedAt || task.createdAtStr || task.createdAt;
    const startTs = parseDateSafe(startRaw);
    if (Number.isNaN(startTs)) return '--';
    const isActive = ['running', 'waiting_human'].includes(task.status);
    const endRaw = isActive ? Date.now() : (task.finishedAtStr || task.finishedAt || Date.now());
    const endTs = typeof endRaw === 'number' ? endRaw : parseDateSafe(endRaw);
    const ms = endTs - startTs;
    if (Number.isNaN(ms) || ms < 0) return '--';
    const totalSec = Math.floor(ms / 1000);
    const min = Math.floor(totalSec / 60);
    const sec = totalSec % 60;
    if (min > 0) {
      return `${min}分${sec}秒`;
    }
    return `${sec}秒`;
  };

  // 获取已执行的阶段列表（去重 + 按 sequenceNo 排序）
  const completedStages = (task) => {
    if (!task?.stageResults?.length) return [];
    return latestStageResults(task.stageResults);
  };

  // el-steps 的 active 索引：取第一个非 success 状态的阶段，全完成则返回总数
  const activeStepIndex = (task) => {
    const stages = completedStages(task);
    const idx = stages.findIndex(
      (s) => !['succeeded', 'completed', 'success'].includes(s.status)
    );
    return idx === -1 ? stages.length : idx;
  };

  // 判断是否全部阶段完成且最后阶段有 uid（用于展示完成提示）
  const isAnalysisCompleted = (task) => {
    const stages = completedStages(task);
    if (!stages.length) return false;
    const allDone = stages.every((s) => ['succeeded', 'completed', 'success'].includes(s.status));
    if (!allDone) return false;
    const lastStage = stages[stages.length - 1];
    return !!lastStage?.dataJson?.uid;
  };

  // ==================== 思考过程 events 处理 ====================

  /**
   * 处理 task.events，同时合并 THINKING_BLOCK_DELTA（推理）与 TEXT_BLOCK_DELTA（说明）
   * 返回 [{ id, isThinking, text, time }]
   */
  const processTaskEvents = (events = [], outputText = '') => {
    const result = [];
    const blocks = new Map();
    const outputTrimmed = (outputText || '').trim();

    for (const event of events ?? []) {
      if (!['THINKING_BLOCK_DELTA', 'TEXT_BLOCK_DELTA'].includes(event?.eventType)) {
        continue;
      }
      const payload = event.payloadJson ?? {};
      const chunk = payload.text ?? '';
      if (!chunk) {
        continue;
      }
      const key = `${event.eventType}:${event.runId}:${payload.reply_id}:${payload.block_id}`;
      if (!blocks.has(key)) {
        const entry = {
          id: event.id || key,
          isThinking: event.eventType === 'THINKING_BLOCK_DELTA',
          text: chunk,
          time: event.createdAtStr || '',
        };
        blocks.set(key, entry);
        result.push(entry);
      } else {
        blocks.get(key).text += chunk;
      }
    }

    return result.filter((item) => {
      const clean = item.text.trim();
      return clean.length >= 4 && (!outputTrimmed || clean !== outputTrimmed);
    });
  };

  return {
    stageLabel,
    statusText,
    stepStatus,
    completedStageCount,
    progressStages,
    formatDuration,
    completedStages,
    activeStepIndex,
    isAnalysisCompleted,
    processTaskEvents,
    extractMessageTasks,
    getTaskScreeningUid,
    formatFileSize,
    normalizeStageStatus,
    formatShortTime,
    isNearBottom,
    buildTaskStages,
    getCotLiveStatusText,
  };
}
