import { computed } from 'vue'

/**
 * 历史会话侧边栏展示辅助（单一职责）：
 * - 未读红点判定、未读总数统计
 * - 状态圆点样式/文案、悬浮提示与相对时间格式化
 */
export function useHistoryFormatting({ route, conversations }) {
  function isUnread(item) {
    return Boolean(
      item &&
        (item.hasUnreadResult || item.readStatus === 1) &&
        route.query?.conversation !== item.id
    )
  }

  const unreadCount = computed(
    () => (conversations.value || []).filter((item) => isUnread(item)).length
  )

  function statusDotClass(item) {
    const waitingAsyncJob = item.waiting_async_job_count || 0
    if (
      (item.runningTaskCount || 0) > 0 ||
      waitingAsyncJob > 0 ||
      (item.queuedTaskCount || 0) > 0
    ) {
      return 'is-running'
    }
    if ((item.waitingHumanCount || 0) > 0) {
      return 'is-waiting'
    }
    if (isUnread(item)) {
      return 'is-unread'
    }
    return 'is-idle'
  }

  function statusDotTitle(item) {
    const waitingAsyncJob = item.waiting_async_job_count || 0
    const running = (item.runningTaskCount || 0) + waitingAsyncJob
    const queued = item.queuedTaskCount || 0
    if (running > 0 || queued > 0) {
      const parts = []
      if (running > 0) {
        parts.push(
          waitingAsyncJob > 0
            ? `运行中 ${running}（含后台处理 ${waitingAsyncJob}）`
            : `运行中 ${running}`
        )
      }
      if (queued > 0) {
        parts.push(`排队 ${queued}`)
      }
      return parts.join(' · ')
    }
    if ((item.waitingHumanCount || 0) > 0) {
      return '有子任务等待人工确认'
    }
    if (isUnread(item)) {
      return '分析已完成，点击查看新结果'
    }
    return ''
  }

  function itemTooltip(item) {
    const status = statusDotTitle(item)
    return status ? `${item.title || '新对话'}（${status}）` : item.title || '新对话'
  }

  function formatRelativeTime(ts) {
    if (!ts) {
      return ''
    }
    const normalized = typeof ts === 'string' ? ts.replace(' ', 'T') : ts
    const date = new Date(normalized)
    if (Number.isNaN(date.getTime())) {
      return ''
    }
    const diffMs = Date.now() - date.getTime()
    const diffMin = Math.floor(diffMs / 60000)
    if (diffMin < 1) {
      return '刚刚'
    }
    if (diffMin < 60) {
      return `${diffMin}分钟前`
    }
    const diffHour = Math.floor(diffMin / 60)
    if (diffHour < 24) {
      return `${diffHour}小时前`
    }
    const diffDay = Math.floor(diffHour / 24)
    if (diffDay === 1) {
      return '昨天'
    }
    const mm = String(date.getMonth() + 1).padStart(2, '0')
    const dd = String(date.getDate()).padStart(2, '0')
    return `${mm}-${dd}`
  }

  return {
    isUnread,
    unreadCount,
    statusDotClass,
    statusDotTitle,
    itemTooltip,
    formatRelativeTime
  }
}
