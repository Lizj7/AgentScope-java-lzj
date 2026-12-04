import { expect, test } from '@playwright/test'
import fixture from '../src/test/fixtures/customer-relation-v1.json' with { type: 'json' }

test('default conversation remembers history, routes one explicit mention and shows task result', async ({ page }) => {
  const submissions = []
  let current = { id: 'c1', title: '新对话', model_name: 'model', status: 'idle', messages: [] }
  let task = { id: 'task1', agent_id: 'agent', status: 'waiting_human', model_name: 'model', current_stage: 'entity_resolution',
    events: [], stage_results: [], pending_interaction: { id: 'review', request_json: fixture.request } }
  const json = (body) => ({ contentType: 'application/json', body: JSON.stringify(body) })
  await page.route('**/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/models')) return route.fulfill(json({ default_model: 'model', models: ['model'] }))
    if (path.endsWith('/agents')) return route.fulfill(json([{ id: 'agent', name: '舆情分析', description: '专业分析' }]))
    if (path.endsWith('/sessions')) return route.fulfill(json([{ ...task, title: '历史分析任务', input_text: '分析这条新闻' }]))
    if (path.endsWith('/conversations')) return route.fulfill(json(route.request().method() === 'POST' ? current : [current]))
    if (path.endsWith('/messages/stream')) {
      const body = route.request().postDataJSON()
      submissions.push(body)
      const assistant = body.agent_id ? { content: '智能体分析正在等待人工审核。', task, task_session_id: 'task1' }
        : { content: submissions.length === 1 ? '你好，小李。' : submissions.length === 2 ? '你叫小李。' : '根据报告，风险较低。' }
      current = { ...current, title: '小李的聊天', messages: [...current.messages,
        { id: `user${submissions.length}`, role: 'user', content: body.content, agent_id: body.agent_id, status: 'succeeded' },
        { id: `reply${submissions.length}`, role: 'assistant', status: 'succeeded', ...assistant },
      ] }
      return route.fulfill({ contentType: 'text/event-stream', body: `event: complete\ndata: ${JSON.stringify(current)}\n\n` })
    }
    if (path.endsWith('/respond')) {
      task = { ...task, status: 'succeeded', pending_interaction: null, output_text: '风险较低。' }
      current.messages = current.messages.map(message => message.task_session_id ? { ...message, task, content: '# 分析报告\n风险较低。' } : message)
      return route.fulfill(json(task))
    }
    if (path.endsWith('/conversations/c1')) return route.fulfill(json(current))
    return route.fulfill(json([]))
  })
  await page.goto('/runs')
  const editor = page.getByRole('textbox', { name: '消息内容' })
  await editor.fill('我叫小李')
  await page.getByRole('button', { name: '发送 ↑', exact: true }).click()
  await expect(page.locator('.chat-messages')).toContainText('你好，小李。')
  await editor.fill('我叫什么？')
  await page.getByRole('button', { name: '发送 ↑', exact: true }).click()
  await expect(page.locator('.chat-messages')).toContainText('你叫小李。')
  await page.reload()
  await expect(page.locator('.chat-messages')).toContainText('我叫什么？')
  await editor.fill('@舆情')
  await page.getByRole('button', { name: /@舆情分析/ }).click()
  await editor.fill('分析这条新闻')
  await page.getByRole('button', { name: '发送并分析 ↑' }).click()
  await expect(page.locator('.human-review')).toBeVisible()
  await page.locator('.human-review').getByRole('button', { name: '排除全部 / 跳过', exact: true }).click()
  await expect(page.locator('.chat-messages')).toContainText('分析报告')
  await expect(page.locator('.chat-mention')).toHaveCount(0)
  await editor.fill('通俗解释一下')
  await page.getByRole('button', { name: '发送 ↑', exact: true }).click()
  await expect(page.locator('.chat-messages')).toContainText('根据报告，风险较低。')
  expect(submissions.map(body => body.agent_id)).toEqual([null, null, 'agent', null])
  expect(await page.locator('.chat-composer').evaluate(element => element.getBoundingClientRect().bottom <= window.innerHeight)).toBe(true)
  await page.screenshot({ path: '/tmp/agentscope-chat-desktop.png', fullPage: true })
  await page.getByRole('link', { name: '查看分析任务历史' }).click()
  await expect(page).toHaveURL(/tasks\?view=history&conversation=c1/)
  await expect(page.getByRole('button', { name: /历史记录 · 1/ })).toHaveAttribute('aria-pressed', 'true')
  await expect(page.locator('.history-row')).toContainText('历史分析任务')
  await page.locator('.history-row').click()
  await expect(page.getByRole('button', { name: '任务详情', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await expect(page.locator('.final-output')).toContainText('风险较低。')
  await page.getByRole('link', { name: '← 返回对话' }).click()
  await expect(page).toHaveURL(/runs\?conversation=c1/)
  await expect(page.locator('.chat-messages')).toContainText('我叫小李')
  await page.setViewportSize({ width: 390, height: 844 })
  await expect(editor).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  await page.screenshot({ path: '/tmp/agentscope-chat-mobile.png', fullPage: true })
})

test('the supervisor sends a structured mention and shows the delegated agent', async ({ page }) => {
  const supervisor = { id: '00000000-0000-0000-0000-000000000000', name: '主智能体', description: '按本轮任务选择专业智能体' }
  let current = { id: 'delegated-chat', title: '新对话', model_name: 'model', status: 'idle', messages: [] }
  const task = { id: 'task1', agent_id: 'agent', status: 'waiting_human', model_name: 'model', current_stage: 'entity_resolution',
    events: [], stage_results: [], pending_interaction: { id: 'review', request_json: fixture.request } }
  const json = body => ({ contentType: 'application/json', body: JSON.stringify(body) })
  await page.route('**/api/v1/**', route => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/models')) return route.fulfill(json({ default_model: 'model', models: ['model'] }))
    if (path.endsWith('/agents')) return route.fulfill(json([{ id: 'agent', name: '舆情分析', description: '专业分析' }]))
    if (path.endsWith('/agent-options')) return route.fulfill(json([supervisor]))
    if (path.endsWith('/conversations')) return route.fulfill(json(route.request().method() === 'POST' ? current : []))
    if (path.endsWith('/messages/stream')) {
      const request = route.request().postDataJSON()
      expect(request).toMatchObject({ agent_id: supervisor.id, content: '请分析这则舆情。' })
      current = { ...current, messages: [
        { id: 'user', role: 'user', content: request.content, agent_id: supervisor.id, status: 'succeeded' },
        { id: 'reply', role: 'assistant', content: '正在等待人工审核。', agent_id: supervisor.id, status: 'succeeded', task },
      ] }
      return route.fulfill({ contentType: 'text/event-stream', body: `event: complete\ndata: ${JSON.stringify(current)}\n\n` })
    }
    return route.fulfill(json(current))
  })
  await page.goto('/runs')
  await page.getByRole('button', { name: '@ 选择智能体' }).click()
  await page.getByRole('button', { name: /主智能体/ }).click()
  await page.getByRole('textbox', { name: '消息内容' }).fill('请分析这则舆情。')
  await page.getByRole('button', { name: /发送并分析/ }).click()
  await expect(page.getByText('执行智能体 · 舆情分析')).toBeVisible()
  await expect(page.locator('.human-review')).toBeVisible()
  await expect(page.locator('.chat-mention')).toHaveCount(0)
  await page.screenshot({ path: '/tmp/agentscope-super-agent-delegated.png' })
})

test('displays the first streamed chunk while the server is still generating', async ({ page }) => {
  const { createServer } = await import('node:http')
  let finish
  const current = { id: 'stream-chat', title: '流式对话', model_name: 'model', status: 'running', messages: [] }
  const server = createServer(async (request, response) => {
    let body = ''
    for await (const chunk of request) body += chunk
    const message = JSON.parse(body)
    current.messages = [{ id: 'user', request_id: message.request_id, role: 'user', content: message.content, status: 'pending' }]
    response.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache', 'Access-Control-Allow-Origin': '*' })
    response.write(`event: accepted\ndata: ${JSON.stringify(current)}\n\n`)
    response.write(`event: delta\ndata: ${JSON.stringify({ request_id: message.request_id, text: '这是一段实时回复' })}\n\n`)
    finish = () => {
      if (response.writableEnded) return
      const final = { ...current, status: 'idle', messages: [
        { ...current.messages[0], status: 'succeeded' },
        { id: 'assistant', request_id: message.request_id, role: 'assistant', content: '这是一段实时回复，生成完成。', status: 'succeeded' },
      ] }
      response.write(`event: delta\ndata: ${JSON.stringify({ request_id: message.request_id, text: '，生成完成。' })}\n\n`)
      response.end(`event: complete\ndata: ${JSON.stringify(final)}\n\n`)
    }
  })
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  try {
    await page.route('**/api/v1/**', async route => {
      const path = new URL(route.request().url()).pathname
      if (path.endsWith('/messages/stream')) return route.continue({ url: `http://127.0.0.1:${server.address().port}/stream` })
      const body = path.endsWith('/models') ? { default_model: 'model', models: ['model'] }
        : path.endsWith('/conversations') && route.request().method() === 'POST' ? { ...current, status: 'idle', messages: [] } : []
      await route.fulfill({ contentType: 'application/json', body: JSON.stringify(body) })
    })
    await page.goto('/runs')
    await page.getByRole('textbox', { name: '消息内容' }).fill('请流式回复')
    await page.getByRole('button', { name: '发送 ↑', exact: true }).click()
    await expect(page.locator('.chat-message.assistant')).toContainText('这是一段实时回复')
    await expect(page.locator('.chat-message.assistant')).not.toContainText('生成完成')
    await expect(page.getByRole('textbox', { name: '消息内容' })).toHaveValue('')
    await expect(page.getByRole('textbox', { name: '消息内容' })).toBeDisabled()
    await page.screenshot({ path: '/tmp/agentscope-streaming-reply.png', fullPage: true })
    finish()
    await expect(page.locator('.chat-message.assistant')).toContainText('这是一段实时回复，生成完成。')
    await expect(page.getByRole('textbox', { name: '消息内容' })).toBeEnabled()
  } finally {
    finish?.()
    await page.close()
    await new Promise(resolve => server.close(resolve))
  }
})
