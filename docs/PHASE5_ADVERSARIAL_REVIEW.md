# 阶段 5 对抗性审查

审查基线为阶段 4 提交 `e6526b7`，审查本身只读。以下是灰度前需要跟踪的风险及当前处理状态。

| 严重度 | 风险 | 阶段 5 处理 |
| --- | --- | --- |
| P0 | Python 会把 Java envelope 静默解析成空 AgentState | readiness 增加 legacy routing 硬门禁；Python 拒绝逻辑和粘性路由仍待部署验证 |
| P0 | Java MCP 共享配置令旧 Python worker 无法启动 MCP | 记录为 legacy worker 启用前硬门槛，当前不得声称 legacy worker 可用 |
| P0/P1 | MCP 管理接口可启动任意本地进程，子进程可能继承服务密钥 | readiness 增加 security 硬门禁；认证、命令限制和最小环境仍待实现 |
| P1 | 过期 worker 可覆盖新重试结果 | Java run 改为 `queued -> running` 原子认领，增加心跳，所有阶段写入和完成操作校验当前 run |
| P1 | heartbeat 与 finish/recovery 反向加锁可能触发死锁 | heartbeat 改为先锁 Session、再更新 Run，与完成和恢复路径保持一致 |
| P1 | 最近 100 条 Session 无法证明 legacy 已排空 | 新增完整 `GET /api/v1/cutover/readiness`，未知 runtime fail closed |
| P1 | 没有影子隔离和灰度粘性 | 模式门禁已加入；隔离 shadow runner 和网关粘性路由仍是阻断项 |
| P1 | MCP `cwd` 未生效 | 当前内置 JAR 使用绝对路径；通用 cwd 语义和非工程目录 fat JAR 测试仍待补齐 |
| P2 | Session 未固定完整 Agent 模型配置 | 新 Session 快照已固定名称、system prompt、模型、温度和最大迭代；旧 Session 保留兼容读取 |
| P2 | Java checkpoint 未校验内部 Session 身份 | 已校验 AgentState 的 `sessionId` 和固定 `userId=platform` |
| P2 | 无备份和恢复验证记录 | 运行手册已定义证据要求；实际备份和恢复演练尚未执行 |

结论：代码现在能够安全地保持 `DRAIN`，并用机器可读 API 明确显示为什么不能进入灰度；当前
仍不具备 `CANARY` 或 `FULL` 的上线条件。不得通过关闭 readiness enforcement 绕过上述问题。
