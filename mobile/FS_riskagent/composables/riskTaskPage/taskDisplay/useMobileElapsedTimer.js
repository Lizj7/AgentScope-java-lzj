import { onUnmounted, ref, watch } from 'vue';

const DONE_STATUSES = ['succeeded', 'completed', 'success', 'failed', 'stopped', 'cancelled', 'interrupted'];

function parseDateSafe(value) {
  if (!value) return NaN;
  if (typeof value === 'string' && value.includes(' ') && !value.includes('T')) {
    return new Date(value.replace(' ', 'T')).getTime();
  }
  return new Date(value).getTime();
}

function formatElapsed(ms) {
  const totalSec = Math.floor(Math.max(0, ms) / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) {
    return `${h}时${String(m).padStart(2, '0')}分`;
  }
  if (m > 0) {
    return `${m}分${String(s).padStart(2, '0')}秒`;
  }
  return `${s}秒`;
}

/** 紧凑耗时格式（用于主对话卡片，如 17m00s / 45s / 1h05m） */
function formatCompactElapsed(ms) {
  const totalSec = Math.floor(Math.max(0, ms) / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) {
    return `${h}h${String(m).padStart(2, '0')}m`;
  }
  if (m > 0) {
    return `${m}m${String(s).padStart(2, '0')}s`;
  }
  return `${s}s`;
}

/** 时钟耗时格式（用于执行进度页顶栏，如 17:00 / 01:05:00） */
function formatClockElapsed(ms) {
  const totalSec = Math.floor(Math.max(0, ms) / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) {
    return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  }
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

/**
 * 移动端任务秒级实时耗时计时器（单一职责）：
 * - running / waiting_human 状态每秒平滑递增，终态按 finishedAt 定格，queued 态返回空串
 */
export function useMobileElapsedTimer(taskGetter) {
  const elapsedDisplay = ref('');
  const compactElapsed = ref('');
  const clockElapsed = ref('');
  let startTs = NaN;
  let timer = null;

  function clearDisplay() {
    elapsedDisplay.value = '';
    compactElapsed.value = '';
    clockElapsed.value = '';
  }

  function applyElapsed(ms) {
    elapsedDisplay.value = formatElapsed(ms);
    compactElapsed.value = formatCompactElapsed(ms);
    clockElapsed.value = formatClockElapsed(ms);
  }

  function stopTimer() {
    if (timer) {
      window.clearInterval(timer);
      timer = null;
    }
  }

  function refreshRunningElapsed() {
    if (Number.isNaN(startTs)) {
      clearDisplay();
      return;
    }
    applyElapsed(Date.now() - startTs);
  }

  function startTimer() {
    refreshRunningElapsed();
    if (timer) return;
    timer = window.setInterval(refreshRunningElapsed, 1000);
  }

  watch(
    taskGetter,
    (task) => {
      if (!task || task.status === 'queued') {
        clearDisplay();
        stopTimer();
        return;
      }
      const startRaw = task.startedAtStr || task.startedAt || task.createdAtStr || task.createdAt;
      startTs = parseDateSafe(startRaw);
      if (Number.isNaN(startTs)) {
        clearDisplay();
        stopTimer();
        return;
      }

      if (DONE_STATUSES.includes(task.status)) {
        const endRaw = task.finishedAtStr || task.finishedAt;
        const endTs = parseDateSafe(endRaw);
        if (!Number.isNaN(endTs)) {
          applyElapsed(endTs - startTs);
        }
        stopTimer();
      } else {
        startTimer();
      }
    },
    { immediate: true, deep: true }
  );

  onUnmounted(() => {
    stopTimer();
  });

  return { elapsedDisplay, compactElapsed, clockElapsed };
}
