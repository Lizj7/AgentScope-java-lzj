import { computed, nextTick, ref, watch } from 'vue'

/**
 * 输入区 @智能体 提及与输入框交互（单一职责）：
 * - 处理 @ 触发检索、智能体选择与清除
 * - 处理输入框自适应高度、快捷键发送与热点词快速填入
 */
export function useAgentMention({ agents, input, editor, canSend, onSend }) {
  const selectedAgent = ref(null)
  const selectedAgentId = ref(null)
  const picker = ref(false)
  const query = ref('')
  const mentionStart = ref(-1)
  const mentionEnd = ref(-1)

  const candidates = computed(() =>
    agents.value.filter((item) =>
      item.name.toLowerCase().includes(query.value.toLowerCase())
    )
  )

  function resizeTextarea() {
    const textarea = editor.value
    if (!textarea) {
      return
    }
    textarea.style.height = 'auto'
    const minHeight = 36
    const maxHeight = 180
    const newHeight = textarea.scrollHeight

    if (newHeight <= minHeight) {
      textarea.style.height = `${minHeight}px`
      textarea.style.overflowY = 'hidden'
    } else if (newHeight >= maxHeight) {
      textarea.style.height = `${maxHeight}px`
      textarea.style.overflowY = 'auto'
    } else {
      textarea.style.height = `${newHeight}px`
      textarea.style.overflowY = 'hidden'
    }
  }

  watch(input, () => {
    nextTick(resizeTextarea)
  })

  function useStarter(topic) {
    input.value = topic.title + topic.desc
    editor.value?.focus()
  }

  function onInput(event) {
    resizeTextarea()
    const caret = event.target.selectionStart
    const prefix = input.value.slice(0, caret)
    const match = prefix.match(/(?:^|\s)@([^@\s]*)$/)
    picker.value = Boolean(match) && !selectedAgent.value
    query.value = match?.[1] ?? ''
    mentionStart.value = match ? prefix.lastIndexOf('@') : -1
    mentionEnd.value = caret
  }

  function chooseAgent(agent) {
    selectedAgent.value = agent
    if (mentionStart.value >= 0) {
      input.value =
        input.value.slice(0, mentionStart.value) + input.value.slice(mentionEnd.value)
    }
    picker.value = false
    mentionStart.value = -1
    editor.value?.focus()
  }

  function handleAgentChange(selectedId) {
    const agent = candidates.value.find((item) => item.id === selectedId)
    selectedAgent.value = agent || null
    if (mentionStart.value >= 0) {
      input.value =
        input.value.slice(0, mentionStart.value) + input.value.slice(mentionEnd.value)
    }
    picker.value = false
    mentionStart.value = -1
    editor.value?.focus()
  }

  function clearSelection() {
    selectedAgent.value = null
    selectedAgentId.value = null
  }

  function resetMentionState() {
    selectedAgent.value = null
    selectedAgentId.value = null
    picker.value = false
    query.value = ''
    mentionStart.value = -1
    mentionEnd.value = -1
  }

  function onKeydown(event) {
    if (event.key === 'Escape') {
      picker.value = false
    }
    if (
      event.key === 'Enter' &&
      !event.isComposing &&
      (event.ctrlKey || event.metaKey) &&
      canSend.value
    ) {
      event.preventDefault()
      onSend()
    }
  }

  return {
    selectedAgent,
    selectedAgentId,
    picker,
    candidates,
    useStarter,
    onInput,
    chooseAgent,
    handleAgentChange,
    clearSelection,
    resetMentionState,
    onKeydown
  }
}
