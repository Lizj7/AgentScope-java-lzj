import './helpers/register-mocks.mjs'
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const {
  DEFAULT_MAIL_FILE_EXTS,
  getMailFileKey,
  isDefaultMailFile,
  selectDefaultMailFiles,
  buildMailAttachmentPayload
} = await import('../src/utils/fileHelper.js')

function readWebSource(relativePath) {
  return readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8')
}

test('selectDefaultMailFiles 同时含 PDF、Excel、MD 时精准勾选 PDF 与 Excel 并排除 MD', () => {
  const files = [
    {
      sessionId: 'sess-1',
      target: 'tasks/sess-1/output/恒大事件_分析过程.md',
      fileName: '恒大事件_分析过程.md'
    },
    {
      sessionId: 'sess-1',
      target: 'tasks/sess-1/output/恒大事件_排查报告.pdf',
      fileName: '恒大事件_排查报告.pdf'
    },
    {
      sessionId: 'sess-1',
      target: 'tasks/sess-1/output/恒大事件_排查名单.xlsx',
      fileName: '恒大事件_排查名单.xlsx'
    },
    {
      sessionId: 'sess-1',
      target: 'tasks/sess-1/output/raw_data.json',
      fileName: 'raw_data.json'
    }
  ]

  const selected = selectDefaultMailFiles(files)
  assert.deepEqual(
    selected.map((file) => file.fileName),
    ['恒大事件_排查报告.pdf', '恒大事件_排查名单.xlsx']
  )
  assert.deepEqual(DEFAULT_MAIL_FILE_EXTS, ['.pdf', '.xlsx', '.xls'])
})

test('selectDefaultMailFiles 支持大小写扩展名、.xls、多任务同名文件与去重', () => {
  const pdfA = {
    sessionId: 'sess-a',
    target: 'tasks/sess-a/output/报告.PDF',
    fileName: '报告.PDF '
  }
  const pdfB = {
    sessionId: 'sess-b',
    target: 'tasks/sess-b/output/报告.PDF',
    fileName: '报告.PDF'
  }
  const xlsFile = {
    sessionId: 'sess-b',
    target: 'tasks/sess-b/output/名单.XLS',
    fileName: '名单.XLS'
  }
  const xlsxFile = {
    sessionId: 'sess-a',
    target: 'tasks/sess-a/output/汇总名单.XLSX',
    fileName: '汇总名单.XLSX'
  }
  const duplicatePdfA = { ...pdfA }
  const mdFile = {
    sessionId: 'sess-a',
    target: 'tasks/sess-a/output/分析.MD',
    fileName: '分析.MD'
  }

  assert.equal(isDefaultMailFile(pdfA), true)
  assert.equal(isDefaultMailFile(xlsFile), true)
  assert.equal(isDefaultMailFile(xlsxFile), true)
  assert.equal(isDefaultMailFile(mdFile), false)
  assert.equal(getMailFileKey(pdfA), 'tasks/sess-a/output/报告.PDF')
  assert.equal(getMailFileKey({ fileName: 'fallback.pdf' }), 'fallback.pdf')

  const selected = selectDefaultMailFiles([pdfA, duplicatePdfA, mdFile, pdfB, xlsFile, xlsxFile])
  assert.deepEqual(
    selected.map((file) => file.target),
    [
      'tasks/sess-a/output/报告.PDF',
      'tasks/sess-b/output/报告.PDF',
      'tasks/sess-b/output/名单.XLS',
      'tasks/sess-a/output/汇总名单.XLSX'
    ]
  )
})

test('selectDefaultMailFiles 单一类型与无 PDF/Excel 时安全兜底', () => {
  const onlyPdf = [
    { target: 't/a.md', fileName: 'a.md' },
    { target: 't/report.pdf', fileName: 'report.pdf' }
  ]
  assert.deepEqual(
    selectDefaultMailFiles(onlyPdf).map((file) => file.fileName),
    ['report.pdf']
  )

  const onlyExcel = [
    { target: 't/a.md', fileName: 'a.md' },
    { target: 't/list.xlsx', fileName: 'list.xlsx' }
  ]
  assert.deepEqual(
    selectDefaultMailFiles(onlyExcel).map((file) => file.fileName),
    ['list.xlsx']
  )

  const noDefaultTypes = [
    { target: 't/a.md', fileName: 'a.md' },
    { target: 't/chart.png', fileName: 'chart.png' },
    { target: 't/data.csv', fileName: 'data.csv' }
  ]
  assert.deepEqual(selectDefaultMailFiles(noDefaultTypes), [])
  assert.deepEqual(selectDefaultMailFiles([]), [])
  assert.deepEqual(selectDefaultMailFiles(null), [])
  assert.deepEqual(selectDefaultMailFiles(undefined), [])
  assert.deepEqual(selectDefaultMailFiles([{ target: '', fileName: '' }, null]), [])
})

test('buildMailAttachmentPayload 支持多附件、回退 sessionId 并去重', () => {
  const payload = buildMailAttachmentPayload(
    [
      {
        target: 'tasks/sess-1/output/报告.pdf',
        sessionId: 'sess-1',
        fileName: '报告.pdf'
      },
      {
        target: 'tasks/sess-2/output/名单.xlsx',
        fileName: '名单.xlsx'
      },
      {
        target: 'tasks/sess-1/output/报告.pdf',
        sessionId: 'sess-1',
        fileName: '报告.pdf'
      },
      null,
      { target: '', fileName: '' }
    ],
    'sess-fallback'
  )

  assert.deepEqual(payload, {
    sessionId: 'sess-1',
    fileName: '报告.pdf',
    fileNames: ['报告.pdf', '名单.xlsx'],
    files: [
      { target: 'tasks/sess-1/output/报告.pdf', sessionId: 'sess-1', fileName: '报告.pdf' },
      { target: 'tasks/sess-2/output/名单.xlsx', sessionId: 'sess-fallback', fileName: '名单.xlsx' }
    ]
  })

  assert.deepEqual(buildMailAttachmentPayload([], 'sess-fallback'), {
    sessionId: 'sess-fallback',
    fileName: '',
    fileNames: [],
    files: []
  })
})

test('源码防回归：TaskProgressPanel 顶栏统一发邮件且产物行移除单行发邮件按钮', () => {
  const panelSource = readWebSource('../src/components/sessions/TaskProgressPanel.vue')
  const dockActionsMatch = panelSource.match(
    /<div class="wb-dock-actions">([\s\S]*?)<\/div>/
  )
  assert.ok(dockActionsMatch, '工作区产物顶栏应存在 .wb-dock-actions 容器')
  const dockActions = dockActionsMatch[1]
  const mailBtnIndex = dockActions.indexOf('openWorkspaceMailDialog')
  const collapseBtnIndex = dockActions.indexOf('workspaceExpanded = !workspaceExpanded')
  assert.ok(mailBtnIndex !== -1, '顶栏 .wb-dock-actions 内应绑定统一发邮件操作')
  assert.ok(collapseBtnIndex !== -1, '顶栏 .wb-dock-actions 内应保留收起/展开操作')
  assert.ok(mailBtnIndex < collapseBtnIndex, '统一发邮件按钮应位于收起/展开按钮左侧')
  assert.match(dockActions, /发邮件/)

  const rowActionsMatch = panelSource.match(
    /<div class="wb-file-row-actions"[^>]*>([\s\S]*?)<\/div>/
  )
  assert.ok(rowActionsMatch, '产物文件行应存在 .wb-file-row-actions 容器')
  const rowActions = rowActionsMatch[1]
  assert.match(rowActions, /预览/)
  assert.match(rowActions, /下载/)
  assert.doesNotMatch(rowActions, /发邮件/)
  assert.doesNotMatch(panelSource, /openFileMailDialog/)
  assert.match(panelSource, /:workspace-files="availableFiles"/)
  assert.match(panelSource, /全部 \(\{\{ availableFiles\.length \}\}\)/)
})

test('源码防回归：TaskMailDialog 支持多选并默认勾选 PDF/Excel，看板卡片快捷入口保持贯通', () => {
  const dialogSource = readWebSource('../src/components/sessions/TaskMailDialog.vue')
  const composableSource = readWebSource('../src/composables/sessions/useTaskMailDialog.js')
  const boardCardSource = readWebSource('../src/components/sessions/TaskBoardCard.vue')

  assert.match(dialogSource, /el-checkbox/)
  assert.match(dialogSource, /已选 \{\{ selectedMailFiles\.length \}\} 个/)
  assert.doesNotMatch(dialogSource, /mail-file-radio/)
  assert.match(composableSource, /selectDefaultMailFiles/)
  assert.match(composableSource, /buildMailAttachmentPayload/)
  assert.match(boardCardSource, /emit\('send-mail', \{ task, files: taskFiles \}\)/)
})
