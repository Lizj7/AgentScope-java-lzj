import { computed, onScopeDispose, ref } from 'vue'

const STORAGE_KEY = 'risk_agent_split_left_ratio'
const DEFAULT_RATIO = 52.5
const MIN_LEFT_PX = 380
const MIN_RIGHT_PX = 340
const MIN_RATIO = 28
const MAX_RATIO = 76
const HANDLE_WIDTH_PX = 14

function clampRatio(value) {
  if (!Number.isFinite(value)) {
    return DEFAULT_RATIO
  }
  return Math.min(MAX_RATIO, Math.max(MIN_RATIO, Math.round(value * 10) / 10))
}

function loadSavedRatio() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (raw !== null) {
      return clampRatio(Number.parseFloat(raw))
    }
  } catch (e) {
    // 忽略本地存储读取异常
  }
  return DEFAULT_RATIO
}

function saveRatio(value) {
  try {
    window.localStorage.setItem(STORAGE_KEY, String(value))
  } catch (e) {
    // 忽略本地存储写入异常
  }
}

/**
 * 对话区与右侧任务工作台拖动调宽（单一职责）：
 * - 通过中间分隔条实时调整左右分栏比例，兼顾像素最小宽度与百分比上下限
 * - 自动持久化用户偏好比例，支持双击恢复默认比例并在卸载时清理监听
 */
export function useSplitPaneResize({ activeTask, panelCollapsed }) {
  const layoutRef = ref(null)
  const leftRatio = ref(loadSavedRatio())
  const isResizing = ref(false)

  const splitLayoutStyle = computed(() => {
    if (!activeTask.value || panelCollapsed.value) {
      return {}
    }
    const left = leftRatio.value
    const right = Math.round((100 - left) * 10) / 10
    return {
      gridTemplateColumns: `minmax(0, ${left}fr) ${HANDLE_WIDTH_PX}px minmax(0, ${right}fr)`
    }
  })

  let moveHandler = null
  let upHandler = null

  function stopResize(persist = true) {
    if (!isResizing.value) {
      return
    }
    isResizing.value = false
    if (moveHandler) {
      window.removeEventListener('mousemove', moveHandler)
      moveHandler = null
    }
    if (upHandler) {
      window.removeEventListener('mouseup', upHandler)
      window.removeEventListener('blur', upHandler)
      upHandler = null
    }
    document.body.style.cursor = ''
    document.body.style.userSelect = ''
    if (persist) {
      saveRatio(leftRatio.value)
    }
  }

  function startResize(event) {
    if (event.button !== 0 || !activeTask.value || panelCollapsed.value) {
      return
    }
    const layoutEl = layoutRef.value
    if (!layoutEl) {
      return
    }
    event.preventDefault()
    isResizing.value = true
    document.body.style.cursor = 'col-resize'
    document.body.style.userSelect = 'none'

    moveHandler = (moveEvent) => {
      const rect = layoutEl.getBoundingClientRect()
      const usableWidth = rect.width - HANDLE_WIDTH_PX
      if (usableWidth <= 0) {
        return
      }
      const rawLeftPx = moveEvent.clientX - rect.left - HANDLE_WIDTH_PX / 2
      const minLeft = Math.max(MIN_LEFT_PX, (usableWidth * MIN_RATIO) / 100)
      const maxLeft = Math.min(
        usableWidth - MIN_RIGHT_PX,
        (usableWidth * MAX_RATIO) / 100
      )
      const boundedPx =
        minLeft <= maxLeft
          ? Math.min(maxLeft, Math.max(minLeft, rawLeftPx))
          : usableWidth * (DEFAULT_RATIO / 100)
      leftRatio.value = clampRatio((boundedPx / usableWidth) * 100)
    }

    upHandler = () => {
      stopResize(true)
    }

    window.addEventListener('mousemove', moveHandler)
    window.addEventListener('mouseup', upHandler)
    window.addEventListener('blur', upHandler)
  }

  function resetSplitRatio() {
    leftRatio.value = DEFAULT_RATIO
    saveRatio(DEFAULT_RATIO)
  }

  onScopeDispose(() => {
    stopResize(false)
  })

  return {
    layoutRef,
    leftRatio,
    isResizing,
    splitLayoutStyle,
    startResize,
    resetSplitRatio
  }
}
