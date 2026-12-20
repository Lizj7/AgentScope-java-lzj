import { latestStageResults, stageLabel } from '@/pages/FS_riskagent/utils/display';
import { taskScreeningGetId } from '@/pages/FS_riskagent/utils/task-results';
import {
  WAITING_ASYNC_JOB_STATUS,
  extractLatestCotPreview,
  getAsyncJobStatusLabel,
  parseAsyncJobProgress,
} from '@/pages/FS_riskagent/utils/asyncJobUtils';


const STATUS_TEXT_MAP = {
  queued: '排队中',
  succeeded: '已完成',
  running: '分析中',
  waiting_async_job: '后台处理中',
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
  waiting_async_job: 'process',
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

/** 默认总阶段数（分母固定为 4，若实际阶段超出则自动放大避免出现 5/4） */
export const DEFAULT_TOTAL_STAGES = 4;

/** 提取 HH:mm:ss 紧凑时间 */
export function formatShortTime(tsStr) {
  if (!tsStr) return '';
  const match = String(tsStr).match(/\b(\d{2}:\d{2}:\d{2})\b/);
  return match ? match[1] : String(tsStr);
}

/** 格式化完整时间戳（如 2026-12-17 09:55:00，供阶段进度详情卡片展示） */
export function formatFullTime(tsStr) {
  if (!tsStr) return '';
  const raw = String(tsStr).trim();
  if (/^\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}/.test(raw)) {
    return raw.slice(0, 19);
  }
  const ts = parseDateSafe(raw);
  if (Number.isNaN(ts)) return raw;
  const d = new Date(ts);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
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
      fullTime: formatFullTime(item.createdAtStr || item.createdAt),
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
      fullTime: formatFullTime(task.updatedAtStr || task.startedAtStr || task.createdAtStr),
      raw: null,
    });
  }
  return list;
}

/**
 * 计算子任务阶段分数（如 3/4）：
 * - 分母默认固定为 4（若后端返回更大值或实际阶段超过 4，则动态取最大值）
 * - 分子取当前阶段总数，运行中初始化阶段兜底为 1
 */
export function getTaskStageProgress(task, stageNameMap = {}, defaultTotal = DEFAULT_TOTAL_STAGES) {
  const stages = buildTaskStages(task, stageNameMap);
  const backendTotal = Number(task?.totalStages) || 0;
  const total = Math.max(defaultTotal, backendTotal, stages.length);
  let current = stages.length;
  if (current === 0 && ['running', WAITING_ASYNC_JOB_STATUS, 'waiting_human'].includes(task?.status)) {
    current = 1;
  }
  return {
    current,
    total,
    text: `${current}/${total}`,
  };
}

/** 提取当前正在调用中的工具名称（用于主对话折叠过程条实时提示） */
export function extractActiveRunningTool(task, toolNameMap = {}) {
  if (task?.status !== 'running') {
    return '';
  }
  const states = new Map();
  for (const event of task?.events ?? []) {
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event?.eventType)) {
      continue;
    }
    const payload = event.payloadJson ?? {};
    const key = `${event.runId}:${payload.tool_call_id}`;
    const name = toolNameMap[payload.tool_name] || payload.tool_name || '';
    if (event.eventType === 'TOOL_CALL_START' && name) {
      states.set(key, { name, running: true });
    } else if (event.eventType === 'TOOL_RESULT_END' && states.has(key)) {
      states.get(key).running = false;
    }
  }
  for (const item of [...states.values()].reverse()) {
    if (item.running) {
      return item.name;
    }
  }
  return '';
}

/** 派生主对话卡片上方单行「执行过程」折叠摘要文案 */
export function buildTraceSummaryText(task, stageNameMap = {}, toolNameMap = {}) {
  if (!task) return '';
  const stages = buildTaskStages(task, stageNameMap);
  const currentStageName = task.currentStage
    ? (task.stageResults?.find((item) => item.stageCode === task.currentStage)?.stageName ||
        stageNameMap[task.currentStage] ||
        stageLabel(task.currentStage))
    : '';
  const activeTool = extractActiveRunningTool(task, toolNameMap);
  const status = task.status;

  if (status === WAITING_ASYNC_JOB_STATUS) {
    const job = task.active_async_job || null;
    const progress = parseAsyncJobProgress(job);
    const label = getAsyncJobStatusLabel(job);
    const parts = [label];
    if (progress?.stageText) {
      parts.push(progress.stageText);
    }
    if (progress?.countText) {
      parts.push(`进度 ${progress.countText}`);
    }
    return parts.join(' · ');
  }
  if (status === 'running') {
    if (currentStageName && activeTool) {
      return `正在推进「${currentStageName}」· 调用 ${activeTool}`;
    }
    if (currentStageName) {
      return `正在推进「${currentStageName}」· 深度分析中…`;
    }
    if (activeTool) {
      return `正在调用 ${activeTool}…`;
    }
    return '子智能体正在初始化分析…';
  }
  if (['succeeded', 'completed', 'success'].includes(status)) {
    return stages.length > 0 ? `已完成 ${stages.length} 个分析阶段` : '分析任务已完成';
  }
  if (status === 'waiting_human') {
    return `等待人工确认「${currentStageName || '排查范围'}」`;
  }
  if (['cancelled', 'stopped'].includes(status)) {
    return stages.length > 0 ? `已终止 · 已执行 ${stages.length} 个阶段` : '任务已终止';
  }
  return stages.length > 0 ? `已执行 ${stages.length} 个阶段` : '执行过程记录';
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

  // 根据已完成阶段数量展示进度条状态，阶段数由 buildTaskStages 动态决定；无阶段数据时兜底渲染 5 段灰色进度条
  const progressStages = (task) => {
    const stages = buildTaskStages(task);
    const total = stages.length;
    if (!total) return Array.from({ length: 5 }, () => ({ done: false }));
    const doneCount = completedStageCount(task);
    // 任务整体成功时全部标记为完成
    const allDone = task && ['succeeded', 'completed', 'success'].includes(task.status);
    const finalDoneCount = allDone ? total : doneCount;
    return Array.from({ length: total }, (_, idx) => ({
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
    const isActive = ['running', WAITING_ASYNC_JOB_STATUS, 'waiting_human'].includes(task.status);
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
    formatFullTime,
    isNearBottom,
    buildTaskStages,
    getTaskStageProgress,
    extractActiveRunningTool,
    buildTraceSummaryText,
    getCotLiveStatusText,
    extractLatestCotPreview,
  };
}
