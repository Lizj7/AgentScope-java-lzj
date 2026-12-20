/**
 * 移动端异步外部服务作业（waiting_async_job）与任务看板纯函数工具集：
 * - 与 PC 端 web/src/composables/sessions/asyncJobUtils.js 及 sessionTaskUtils.js 保持口径完全一致
 * - 对齐后端 SessionViews.AsyncServiceJobView（job_id / tool_name / status / progress_json）
 */

export const WAITING_ASYNC_JOB_STATUS = 'waiting_async_job';

export const POLLING_TASK_STATUSES = ['running', 'queued', WAITING_ASYNC_JOB_STATUS];

export const ACTIVE_TASK_STATUSES = ['queued', 'running', WAITING_ASYNC_JOB_STATUS, 'waiting_human'];

export const SUCCESS_TASK_STATUSES = ['succeeded', 'completed', 'success'];

export const TERMINATED_TASK_STATUSES = ['cancelled', 'stopped'];

export const ASYNC_TOOL_LABELS = {
  ExecuteCustomerScreening: '名单排查中',
};

export const ASYNC_EVENT_LABELS = {
  ASYNC_SERVICE_DISPATCHED: '已派发后台服务',
  ASYNC_SERVICE_PROGRESS: '后台服务进度更新',
  ASYNC_SERVICE_COMPLETED: '后台服务已完成',
  ASYNC_SERVICE_FAILED: '后台服务执行失败',
};

export function isWaitingAsyncJob(status) {
  return status === WAITING_ASYNC_JOB_STATUS;
}

export function isActiveTaskStatus(status) {
  return ACTIVE_TASK_STATUSES.includes(status);
}

export function isSucceededTaskStatus(status) {
  return SUCCESS_TASK_STATUSES.includes(status);
}

export function isTerminatedTaskStatus(status) {
  return TERMINATED_TASK_STATUSES.includes(status);
}

export function getAsyncJobStatusLabel(activeAsyncJob) {
  const toolName =
    typeof activeAsyncJob?.tool_name === 'string' ? activeAsyncJob.tool_name.trim() : '';
  return ASYNC_TOOL_LABELS[toolName] || '后台处理中';
}

export function getTaskStatusLabel(
  taskOrStatus,
  statusLabelMap,
  queuePosition = 0,
  fallbackJob = null
) {
  const isTaskObj = Boolean(taskOrStatus && typeof taskOrStatus === 'object');
  const status = isTaskObj ? taskOrStatus.status || 'running' : taskOrStatus || 'running';
  if (status === 'queued' && queuePosition > 0) {
    return `排队第 ${queuePosition} 位`;
  }
  if (status === WAITING_ASYNC_JOB_STATUS) {
    const job = fallbackJob ?? (isTaskObj ? taskOrStatus.active_async_job : null);
    return getAsyncJobStatusLabel(job);
  }
  if (isTerminatedTaskStatus(status)) {
    return statusLabelMap?.[status] || '已终止';
  }
  return statusLabelMap?.[status] || status;
}

/**
 * 安全解析 active_async_job.progress_json（兼容对象或 JSON 字符串）。
 * 当为空、非法 JSON、非普通对象或 total <= 0 时安全降级不抛错。
 */
export function parseAsyncJobProgress(activeAsyncJob) {
  const raw = activeAsyncJob?.progress_json;
  if (!raw) {
    return null;
  }
  let parsed = raw;
  if (typeof raw === 'string') {
    const trimmed = raw.trim();
    if (!trimmed) {
      return null;
    }
    try {
      parsed = JSON.parse(trimmed);
    } catch {
      return null;
    }
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return null;
  }

  const rawCompleted = Number(parsed.completed);
  const rawTotal = Number(parsed.total);
  const flooredTotal = Number.isFinite(rawTotal) ? Math.floor(rawTotal) : 0;
  const hasCount = flooredTotal > 0;
  const hasValidCompleted = Number.isFinite(rawCompleted) && rawCompleted >= 0;

  const total = hasCount ? flooredTotal : 0;
  const completed =
    hasCount && hasValidCompleted ? Math.min(Math.floor(rawCompleted), total) : 0;
  const percent = hasCount ? Math.round((completed / total) * 100) : null;

  const step = typeof parsed.step === 'string' ? parsed.step.trim() : '';
  const message = typeof parsed.message === 'string' ? parsed.message.trim() : '';
  const stageText = message || step;
  const countText = hasCount ? `${completed} / ${total}` : '';

  if (!stageText && !countText) {
    return null;
  }

  return {
    step,
    message,
    stageText,
    completed,
    total,
    hasCount,
    countText,
    percent,
  };
}

/**
 * 剥离常见 Markdown 标记并压平为单行纯文本摘要（供折叠条预览使用）
 */
export function stripMarkdownForPreview(text, maxLength = 36) {
  if (!text || typeof text !== 'string') {
    return '';
  }
  const clean = text
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/`([^`]*)`/g, '$1')
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/^\s{0,3}(?:#{1,6}|>+|-|\*|\+|\d+\.)\s+/gm, '')
    .replace(/(\*\*|__|~~|\*|_)/g, '')
    .replace(/\s+/g, ' ')
    .trim();

  if (!clean) {
    return '';
  }
  if (maxLength > 0 && clean.length > maxLength) {
    return `${clean.slice(0, maxLength).trim()}…`;
  }
  return clean;
}

/**
 * 提取「模型思考过程」折叠条的单行实时/历史摘要预览
 */
export function extractLatestCotPreview(
  cotBlocks = [],
  cotLiveStatusText = '',
  isRunning = false,
  maxLength = 36
) {
  if (isRunning && cotLiveStatusText) {
    return cotLiveStatusText;
  }
  if (Array.isArray(cotBlocks) && cotBlocks.length > 0) {
    for (let i = cotBlocks.length - 1; i >= 0; i--) {
      const preview = stripMarkdownForPreview(cotBlocks[i]?.text, maxLength);
      if (preview) {
        return preview;
      }
    }
  }
  if (isRunning) {
    return '模型正在思考分析中…';
  }
  return '点击按需查看模型推理过程';
}

export const BOARD_CATEGORY_PRIORITY = {
  waiting_human: 0,
  waiting_async_job: 1,
  running: 1,
  queued: 2,
  pending: 2,
  failed: 3,
  interrupted: 4,
  stopped: 4,
  cancelled: 4,
  succeeded: 5,
  completed: 5,
  success: 5,
};

/**
 * 将后端任务状态归类到统一看板筛选分组
 */
export function getTaskBoardCategory(status) {
  if (['running', WAITING_ASYNC_JOB_STATUS, 'queued', 'pending'].includes(status)) {
    return 'active';
  }
  if (status === 'waiting_human') {
    return 'waiting_human';
  }
  if (SUCCESS_TASK_STATUSES.includes(status)) {
    return 'succeeded';
  }
  return 'abnormal';
}

/**
 * 构建移动端看板筛选 Tab：常驻 4 态（全部 / 进行中 / 已完成 / 异常中断），
 * 仅当 waitingHuman > 0 时动态插入「待确认」Tab
 */
export function buildTaskBoardTabs(tasks = [], counts = null) {
  const list = Array.isArray(tasks) ? tasks : [];
  const computed = {
    all: list.length,
    active: 0,
    waiting_human: 0,
    succeeded: 0,
    abnormal: 0,
    waitingAsyncJob: 0,
    queued: 0,
  };
  for (const task of list) {
    const status = task?.status;
    const cat = getTaskBoardCategory(status);
    computed[cat] += 1;
    if (status === WAITING_ASYNC_JOB_STATUS) {
      computed.waitingAsyncJob += 1;
    } else if (status === 'queued') {
      computed.queued += 1;
    }
  }
  const waitingHumanCount = counts?.waitingHuman ?? computed.waiting_human;

  const tabs = [
    { key: 'all', label: '全部', count: computed.all },
    {
      key: 'active',
      label: '进行中',
      count: computed.active,
      waitingAsyncJob: counts?.waitingAsyncJob ?? computed.waitingAsyncJob,
      queued: counts?.queued ?? computed.queued,
    },
  ];
  if (waitingHumanCount > 0) {
    tabs.push({
      key: 'waiting_human',
      label: '待确认',
      count: waitingHumanCount,
      alert: true,
    });
  }
  tabs.push(
    { key: 'succeeded', label: '已完成', count: computed.succeeded },
    { key: 'abnormal', label: '异常中断', count: computed.abnormal }
  );
  return tabs;
}

function parseTaskTimestamp(task) {
  const raw =
    task?.updatedAtStr ||
    task?.finishedAtStr ||
    task?.startedAtStr ||
    task?.createdAtStr ||
    task?.updatedAt ||
    task?.finishedAt ||
    task?.createdAt;
  if (!raw) {
    return 0;
  }
  const normalized =
    typeof raw === 'string' && raw.includes(' ') && !raw.includes('T')
      ? raw.replace(' ', 'T')
      : raw;
  const ts = new Date(normalized).getTime();
  return Number.isNaN(ts) ? 0 : ts;
}

export function sortBoardTasks(tasks = [], sortMode = 'priority') {
  const list = Array.isArray(tasks) ? tasks : [];
  if (sortMode === 'dispatch') {
    return [...list];
  }
  return list
    .map((task, idx) => ({ task, idx }))
    .sort((a, b) => {
      const pa = BOARD_CATEGORY_PRIORITY[a.task?.status] ?? 4;
      const pb = BOARD_CATEGORY_PRIORITY[b.task?.status] ?? 4;
      if (pa !== pb) {
        return pa - pb;
      }
      const ta = parseTaskTimestamp(a.task);
      const tb = parseTaskTimestamp(b.task);
      if (ta !== tb) {
        return tb - ta;
      }
      return b.idx - a.idx;
    })
    .map((entry) => entry.task);
}

export function filterBoardTasks(tasks = [], filterKey = 'all') {
  const list = Array.isArray(tasks) ? tasks : [];
  if (!filterKey || filterKey === 'all') {
    return list;
  }
  return list.filter((task) => getTaskBoardCategory(task?.status) === filterKey);
}

/**
 * 判断任务/看板/会话是否仍需保持后台轮询（涵盖 running / queued / waiting_async_job）
 */
export function needsConversationPolling(conversation, taskBoard) {
  if (conversation?.status === 'running') {
    return true;
  }
  if ((conversation?.waiting_async_job_count || 0) > 0) {
    return true;
  }
  const messages = conversation?.messages ?? [];
  for (const msg of messages) {
    const taskList = Array.isArray(msg?.tasks) && msg.tasks.length > 0
      ? msg.tasks
      : msg?.task
        ? [msg.task]
        : [];
    if (taskList.some((t) => POLLING_TASK_STATUSES.includes(t?.status))) {
      return true;
    }
  }
  if (
    (taskBoard?.runningCount || 0) > 0 ||
    (taskBoard?.queuedCount || 0) > 0 ||
    (taskBoard?.waiting_async_job_count || 0) > 0
  ) {
    return true;
  }
  return false;
}
