import test from 'node:test';
import assert from 'node:assert/strict';
import {
  WAITING_ASYNC_JOB_STATUS,
  POLLING_TASK_STATUSES,
  ACTIVE_TASK_STATUSES,
  isWaitingAsyncJob,
  isActiveTaskStatus,
  isTerminatedTaskStatus,
  getAsyncJobStatusLabel,
  getTaskStatusLabel,
  parseAsyncJobProgress,
  extractLatestCotPreview,
  getTaskBoardCategory,
  buildTaskBoardTabs,
  sortBoardTasks,
  filterBoardTasks,
  needsConversationPolling,
} from '../utils/asyncJobUtils.js';

test('mobile waiting_async_job 状态集合与标签正确且不误判为已终止', () => {
  assert.equal(isWaitingAsyncJob(WAITING_ASYNC_JOB_STATUS), true);
  assert.equal(isActiveTaskStatus(WAITING_ASYNC_JOB_STATUS), true);
  assert.equal(isTerminatedTaskStatus(WAITING_ASYNC_JOB_STATUS), false);
  assert.equal(POLLING_TASK_STATUSES.includes(WAITING_ASYNC_JOB_STATUS), true);
  assert.equal(ACTIVE_TASK_STATUSES.includes(WAITING_ASYNC_JOB_STATUS), true);

  assert.equal(getAsyncJobStatusLabel({ tool_name: 'ExecuteCustomerScreening' }), '名单排查中');
  assert.equal(getAsyncJobStatusLabel({ tool_name: 'OtherAsyncTool' }), '后台处理中');
  assert.equal(
    getTaskStatusLabel(
      {
        status: WAITING_ASYNC_JOB_STATUS,
        active_async_job: { tool_name: 'ExecuteCustomerScreening' },
      },
      { running: '分析中', cancelled: '已终止' }
    ),
    '名单排查中'
  );
  assert.equal(
    getTaskStatusLabel({ status: 'queued' }, {}, 3),
    '排队第 3 位'
  );
});

test('mobile parseAsyncJobProgress 兼容对象、JSON 字符串与异常降级', () => {
  const fromObj = parseAsyncJobProgress({
    progress_json: { step: 'graph', completed: 12, total: 28, message: '关联图谱查询' },
  });
  assert.equal(fromObj.stageText, '关联图谱查询');
  assert.equal(fromObj.countText, '12 / 28');
  assert.equal(fromObj.percent, 43);
  assert.equal(fromObj.hasCount, true);

  const fromStr = parseAsyncJobProgress({
    progress_json: JSON.stringify({ step: 'scan', completed: 5, total: 10 }),
  });
  assert.equal(fromStr.stageText, 'scan');
  assert.equal(fromStr.percent, 50);

  assert.equal(parseAsyncJobProgress({ progress_json: '{bad json' }), null);
  assert.equal(parseAsyncJobProgress({ progress_json: null }), null);
  assert.equal(parseAsyncJobProgress({ progress_json: { completed: 0, total: 0 } }), null);
});

test('mobile needsConversationPolling 在 waiting_async_job 与计数存在时保持轮询', () => {
  assert.equal(
    needsConversationPolling(
      {
        status: 'idle',
        messages: [
          {
            id: 'm1',
            tasks: [{ id: 't1', status: WAITING_ASYNC_JOB_STATUS }],
          },
        ],
      },
      null
    ),
    true
  );
  assert.equal(
    needsConversationPolling({ status: 'idle', messages: [] }, { waiting_async_job_count: 1 }),
    true
  );
  assert.equal(
    needsConversationPolling({ status: 'idle', waiting_async_job_count: 2, messages: [] }, null),
    true
  );
  assert.equal(
    needsConversationPolling(
      {
        status: 'idle',
        messages: [{ id: 'm1', tasks: [{ id: 't1', status: 'succeeded' }] }],
      },
      { runningCount: 0, queuedCount: 0, waiting_async_job_count: 0 }
    ),
    false
  );
});

test('mobile 看板 4 态分类、waitingHuman 条件展示与 CoT 单行预览', () => {
  const tasks = [
    { id: '1', status: 'succeeded', updatedAtStr: '2026-12-20 10:00:00' },
    { id: '2', status: WAITING_ASYNC_JOB_STATUS, updatedAtStr: '2026-12-20 10:01:00' },
    { id: '3', status: 'failed', updatedAtStr: '2026-12-20 10:02:00' },
    { id: '4', status: 'stopped', updatedAtStr: '2026-12-20 10:03:00' },
  ];
  assert.equal(getTaskBoardCategory(WAITING_ASYNC_JOB_STATUS), 'active');
  assert.deepEqual(
    buildTaskBoardTabs(tasks).map((t) => [t.key, t.count]),
    [
      ['all', 4],
      ['active', 1],
      ['succeeded', 1],
      ['abnormal', 2],
    ]
  );
  assert.deepEqual(
    buildTaskBoardTabs([...tasks, { id: '5', status: 'waiting_human' }]).map((t) => t.key),
    ['all', 'active', 'waiting_human', 'succeeded', 'abnormal']
  );
  assert.deepEqual(
    sortBoardTasks(tasks, 'priority').map((t) => t.id),
    ['2', '3', '4', '1']
  );
  assert.deepEqual(
    filterBoardTasks(tasks, 'active').map((t) => t.id),
    ['2']
  );

  assert.equal(
    extractLatestCotPreview([{ text: '**已完成**关联路径排查' }], '', false),
    '已完成关联路径排查'
  );
  assert.equal(extractLatestCotPreview([], '模型正在深度推理…', true), '模型正在深度推理…');
  assert.equal(extractLatestCotPreview([], '', false), '点击按需查看模型推理过程');
});
