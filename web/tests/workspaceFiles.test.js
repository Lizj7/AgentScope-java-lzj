import './helpers/register-mocks.mjs'
import test from 'node:test'
import assert from 'node:assert/strict'
import { reactive } from 'vue'

const { useWorkspaceFilePreview } = await import('../src/composables/sessions/useWorkspaceFilePreview.js')

test('旧文件清单仅展示成功任务和主控汇总，切换范围或重试时同步更新', () => {
  const stopped = { id: 'a', status: 'stopped' }
  const completed = { id: 'b', status: 'succeeded' }
  const props = reactive({
    task: stopped,
    allTasks: [stopped, completed],
    workspaceFiles: ['a', 'b', 'supervisor', 'unknown'].map((sessionId) => ({ sessionId }))
  })
  const { availableFiles, currentTaskFiles, visibleFiles, fileScope, showScopeSwitch } =
    useWorkspaceFilePreview(props)
  assert.equal(showScopeSwitch.value, true)
  assert.deepEqual(visibleFiles.value, [])
  fileScope.value = 'all'
  for (const status of ['stopped', 'cancelled', 'failed', 'queued', 'running', 'waiting_human', 'waiting_async_job']) {
    props.task.status = status
    assert.deepEqual(currentTaskFiles.value, [])
    assert.deepEqual(availableFiles.value.map((f) => f.sessionId), ['b', 'supervisor'])
    assert.deepEqual(visibleFiles.value, availableFiles.value)
  }
  props.task.status = 'succeeded'
  assert.equal(availableFiles.value.length, 3)
  assert.deepEqual(currentTaskFiles.value, [{ sessionId: 'a' }])
  fileScope.value = 'supervisor'
  assert.deepEqual(visibleFiles.value, [{ sessionId: 'supervisor' }])
})
