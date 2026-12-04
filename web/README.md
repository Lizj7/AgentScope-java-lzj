# 前端维护说明

前端使用 Vue 3、JavaScript、Pinia 和 Vue Router，通过 Vite 开发和构建。所有项目脚本都是 `.js`，Vue 单文件组件使用 `<script setup>`，不需要 TypeScript 编译或类型检查。

## 开发与验证

使用 Node.js 20.19+（20.x）和 pnpm 10.34.6，在 `web/` 目录执行：

```bash
pnpm install --frozen-lockfile
pnpm dev
```

开发地址为 `http://127.0.0.1:5173`。默认将 `/api` 代理到 `http://127.0.0.1:8000`。
可在本地 `.env.local` 中设置 `VITE_API_PROXY_TARGET` 指向其他 Java 服务；浏览器 API 前缀通过
`VITE_API_BASE_URL` 配置，默认 `/api/v1`。`VITE_` 变量会进入前端，不能放密码或密钥。

```bash
pnpm test       # 单元测试和组件测试
pnpm test:e2e  # 使用接口模拟的浏览器测试，需要本机 Chrome
pnpm build     # 生产构建，输出 dist/
```

真实 Java API / TiDB 人工审核集成测试由仓库根目录的 Maven 测试启动，使用
`playwright.live.config.js`，具体运行条件见根目录 README。

## 聊天入口

`/runs` 为默认聊天入口。未选择智能体时直接进行多轮 LLM 对话；输入 `@` 并从候选列表选择
智能体，或点击 `@ 智能体`，仅当前消息发送 `agent_id`。发送完成后清除本轮选择。
聊天 ID 保存在 `?conversation=...`，刷新会恢复历史；左侧可以选择历史或新建对话。
分析任务卡片复用阶段进度和人工审核组件，后台轮询完成后将最终报告显示在聊天中。
`/tasks` 默认打开历史记录，选中任务后进入“任务详情”，API `/sessions` 保持兼容。

普通聊天只依赖模型目录，不依赖存在智能体。模型失败保留失败消息并提供重试；
网络异常保留输入及幂等请求 ID。普通聊天使用 POST SSE 逐段显示，首段到达前显示等待状态；收到 `accepted` 后清空输入框。
流式消息接口总超时 210 秒，其他接口保留原超时。任务页顶部“返回对话”通过 query 和
sessionStorage 保存的聊天 ID 恢复原对话。
后端依赖当前 DDL 中的 `jng_chat_conversation`、`jng_chat_message`，数据库准备见 [交付手册](../docs/PROJECT_HANDOVER.md#deployment)。消息 API 与聊天表独立于工作流表。

主要文件：`src/views/ChatView.vue`、`src/api/modules/conversations.js`、
`src/components/sessions/AgentTaskCard.vue` 和 `src/styles/chat.css`。

## 风险分析工作台样式

共享布局使用浅蓝色主题、可收起的左侧导航和顶部页面标签。`/overview` 为总览，
`/relations` 为客户关系查询；默认入口仍为 `/runs`。对话历史位于左侧，支持标题搜索和新建对话。
空白对话中的卡片是输入示例，点击仅填入草稿，不自动发送，也不是实时舆情热点。

聊天中的分析任务提供“执行阶段 / 排查名单 / 分析报告”视图和右侧任务进程。
阶段来自已保存的 `stage_results` 和当前阶段，不在前端定义业务流程。
任务分析完成前仅可查看“执行阶段”；任务成功完成且对应名单或报告已生成后，才启用相应结果视图和报告下载。
切换结果视图保留未提交的人工审核内容；紧凑审核可勾选企业，“高级编辑”可编辑主体、关系、
JSON 和审核意见。报告以 `report_generation` 阶段正文为准，可下载 Markdown。

排查卡片读取阶段 `data_json` 中显式提供的 `screening_results`、`risk_assessments`、
`risk_list`、`ratings` 或 `customers` 数组，并保留原始数据查看入口。支持企业名称、行业、编码、风险等级、
敞口金额及币种、日期、命中原因和建议。兼容既有 `ratings` 的 `name/code/level/reason` 字段；缺失字段显示“未提供 / 未定级”，不推算金额或风险。
没有兼容数组时显示提示，继续通过阶段产物或报告查看结果。最新名单为空时不回退到旧名单，
模拟数据标记和提示继续保留。

样式分别在 `styles/workspace.css`（共享布局）、`styles/chat.css`（聊天与紧凑审核）和
`styles/task-workspace.css`（进程与结果卡片）。`e2e/workspace-style.spec.js` 验证桌面和移动端布局、
结果视图切换、审核内容保留、报告下载及缺失字段处理。

## 代码位置

| 目录或文件 | 用途 |
| --- | --- |
| `src/main.js` | 应用入口 |
| `src/router/index.js` | 页面路由 |
| `src/views/` | 控制台、SKILL、MCP、智能体、任务和客户关系页面 |
| `src/components/` | 通用组件、SKILL 编辑及人工审核组件 |
| `src/api/client.js` | 请求、超时、错误处理和下载 |
| `src/api/modules/` | 按业务划分的 API 调用 |
| `src/stores/` | 会话状态 |
| `src/composables/` | 会话轮询 |
| `src/utils/` | 展示格式及人工审核数据处理 |
| `src/styles/` | 页面样式 |
| `src/test/fixtures/` | 与 Java 后端共享语义的接口样例 |
| `e2e/` | 浏览器测试 |
| `vite.config.js` | 开发代理与构建配置 |
| `vitest.config.js` | 单元测试配置 |

组件参数使用 `defineProps({ ... })`，事件使用 `defineEmits([...])`。
接口对象继续使用后端的 snake_case 字段。人工审核请求和响应包含 `schema_version: 1`；
维护时参考 `src/utils/review.js` 和 `src/test/fixtures/customer-relation-v1.json`，修改后运行测试。

## 内网使用

维护源码时，带上整个 `web/` 工程及 `pnpm-lock.yaml`。内网需要可用的 npm 镜像或事先准备好的
pnpm 离线依赖缓存；已有完整缓存时可执行 `pnpm install --offline --frozen-lockfile`。
第三方依赖可能包含类型声明，但本项目维护的源码和配置均使用 JavaScript。

部署时将 `dist/` 作为静态站点，配置 `/api/` 同源反向代理到 Java 服务。
Vue Router 使用 history 路由，需要将页面路径回退到 `index.html`。构建后的静态文件可直接带入内网部署。
