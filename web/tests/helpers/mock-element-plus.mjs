export const messages = []

export const ElMessage = {
  success(msg) {
    messages.push({ type: 'success', msg })
  },
  error(msg) {
    messages.push({ type: 'error', msg })
  },
  warning(msg) {
    messages.push({ type: 'warning', msg })
  }
}

export function resetMessages() {
  messages.length = 0
}
