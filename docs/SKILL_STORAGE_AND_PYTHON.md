# SKILL 附件存储与 Python 执行

> 附件存储和 ZIP 接口已实现；末尾 Python runner 为待实现方案。内网配置及备份见
> [迁入指南](INTRANET_DEPLOYMENT.md)。文中本地执行记录不代表目标库状态。

## RustFS 附件

Java 后端使用 S3 兼容 SDK 上传附件到 RustFS。连接参数来自 `.env.local` 或环境变量：

```properties
RUSTFS_ENDPOINT=http://127.0.0.1:9000
RUSTFS_ACCESS_KEY=<access-key>
RUSTFS_SECRET_KEY=<secret-key>
RUSTFS_REGION=us-east-1
RUSTFS_BUCKET=agentscope-skills
```

首次上传时自动创建 bucket。应用若运行在 Docker 中，需要把 endpoint 改为其可访问的 RustFS
容器地址；`127.0.0.1` 表示应用所在容器自身。

升级旧库时先检查两张资源表是否缺少 `object_key`，仅对缺列执行
[skill_asset_object_storage.sql](../scripts/sql/skill_asset_object_storage.sql) 中相应 ALTER；
该脚本不幂等，重复执行会报重复列。使用当前全量 DDL 初始化的空库已包含这两列。
开发环境数据库已增加 `jng_skill_builder_asset.object_key` 和 `pmg_skill_asset.object_key`。
旧记录继续从 `content` 读取；新上传的记录只保留空 `content` 和对象 key。
密钥只保存在被 Git 忽略的本地配置中。

附件按**原始字节**的 SHA-256 存储到 `attachments/sha256/<checksum>`。发布和新建版本时复制
对象引用，读取时验证 SHA-256；运行时生成本地 skill 缓存和会话运行目录，二进制文件保持原始内容。
文本文件可以通过现有 skill 工具读取。二进制文件只展示路径、类型和大小，避免把 PDF、图片等
强行解码成文本；可下载原文件或由后续执行工具使用本地文件。

修改文件内容会产生不同 key。删除草稿附件仅删除数据库引用，避免删掉已被其他版本引用的对象。
数据库回滚或上传重复路径可能留下未引用对象，需要后续按数据库引用做垃圾回收。
备份和恢复必须同时保留数据库及 RustFS bucket；本地运行缓存不能替代对象存储备份。

## 上传和下载完整 skill.zip

在 SKILL 工作台的“对话创建”页面点击“导入 skill.zip”，会直接创建可编辑草稿，不调用模型。
ZIP 支持以下两种布局：

```text
SKILL.md                       my-skill/SKILL.md
scripts/check.py               my-skill/scripts/check.py
references/reference.pdf       my-skill/references/reference.pdf
assets/logo.png                my-skill/assets/logo.png
templates/example.docx         my-skill/templates/example.docx
```

`SKILL.md` 必须是 UTF-8，包含 YAML frontmatter 的 `name` 和 `description`。
标识为 2–128 个小写字母、数字或连字符；描述最多 2000 字符。
如果 frontmatter 含 `workflow`，默认导入为主控 skill，也可以显式声明
`skill_type: capability` 或 `skill_type: orchestrator`。主控流程沿用现有工作流校验。
资源路径和文件内容保留，包括标准目录以外的 `templates/`、`LICENSE` 等。
macOS 的 `__MACOSX/` 和 `.DS_Store` 元数据忽略。

草稿编辑区可以上传 PDF、图片、Word、脚本等单独附件，下载每个附件，以及下载完整 ZIP。
下载草稿前，前端会先保存当前编辑内容。发布时，同名 skill 会创建新版本，不覆盖历史版本。
已有 skill 的编辑区也支持“上传 skill.zip 并发布新版本”和下载指定历史版本。
更新包的 name 和类型必须与原 skill 一致；资源集合整体替换，不与上个版本合并。
已有 MCP 依赖在直接上传新版本时保留；草稿发布界面按选中的依赖保存。

下载 ZIP 根据保存的 SKILL.md 和所有附件重新打包，二进制附件字节保持一致；不保证 ZIP 压缩字节、
文件时间或压缩方式与上传文件一致。单个附件下载使用 attachment 与 octet-stream 响应。

| 接口 | 用途 |
| --- | --- |
| `POST /api/v1/skill-builder/sessions/import` | multipart `file` 导入 ZIP 为草稿 |
| `POST /api/v1/skill-builder/sessions/{id}/assets` | multipart `file`、`resource_type`、`relative_path` 上传附件 |
| `GET /api/v1/skill-builder/sessions/{id}/package.zip` | 下载草稿或已发布创建会话的完整包 |
| `GET /api/v1/skill-builder/sessions/{id}/assets/{assetId}/download` | 下载单独草稿附件 |
| `POST /api/v1/skill-builder/sessions/{id}/publish-version/{skillId}` | 将草稿发布为已有 skill 的新版本 |
| `POST /api/v1/skills/{skillId}/versions/import` | multipart `file` 上传 ZIP 并发布新版本 |
| `GET /api/v1/skills/{skillId}/versions/{versionId}/package.zip` | 下载指定版本的完整包 |
| `GET /api/v1/skills/{skillId}/versions/{versionId}/assets/{assetId}/download` | 下载指定版本附件 |

现有 JSON 文本上传接口继续兼容，保留原先的 1 MB 文本限制。
新的 multipart 接口单附件最多 20 MB；ZIP 文件最多 120 MB；解压总内容最多 100 MB、
最多 1000 个条目；SKILL.md 最多 200000 字符。超限返回 413，非法 ZIP 或路径返回 422。
ZIP 导入拒绝路径穿越、绝对路径、反斜杠、保留缓存文件名、重复路径、符号链接、
文件与目录冲突以及损坏的压缩数据。应用不会把 ZIP 提供的路径直接解压到磁盘。

本次不需要新增数据库字段，继续使用已迁移的 `object_key`。

验证：

```sh
mvn verify
pnpm --dir web test
pnpm --dir web build
RUN_RUSTFS_INTEGRATION_TESTS=true mvn test -Dtest=RustFsStorageIntegrationTest
RUN_TIDB_INTEGRATION_TESTS=true mvn test '-Dtest=ExistingTidbCommandIntegrationTest#shouldRoundTripBinaryZipAndKeepHistoricalVersionsUnchanged'
```

真实存储测试会留下少量验证对象。数据库集成测试结束时回滚其业务记录。

## agentscope-java 中执行 Python

SKILL 是提示词和资源包。读取 `scripts/example.py` 只会给模型展示源码，不会运行脚本。
当前平台的正常与调试 agent 都关闭了 Shell 工具。Java 可以调用外部 Python 解释器，
不需要把整个 AgentScope 运行时换成 Python。

建议增加平台自定义工具 `run_skill_script`，并通过现有 Toolkit 的 `registerAgentTool` 注册：

```json
{
  "skillId": "review-skill",
  "path": "scripts/check.py",
  "args": ["--input", "inputs/example.json"]
}
```

执行链路：

1. 根据 runtime session 查询固定版本的 skill，只允许运行该版本已登记的 `scripts/*.py`。
2. 从 RustFS 读取并校验附件，通过 `SkillPackageMaterializer` 写入本次运行目录。
3. Java 使用 `ProcessBuilder(List<String>)` 启动独立 Python 容器，不拼接 shell 命令。
4. 以只读方式挂载 skill 包，提供单独的输入与输出目录，使用非 root 用户，并限制网络、
   CPU、内存、运行时间和输出大小。容器环境不携带应用密钥。
5. 返回 `exit_code`、`stdout`、`stderr`；生成文件上传 RustFS，再把文件引用返回模型。

Python 依赖应预装在指定 runner 镜像中，例如 `pandas`、`openpyxl`、`python-docx`，避免每次运行
临时安装。上传脚本属于用户代码，因此不宜直接在持有数据库和模型密钥的 Java 应用进程环境中执行。
固定可信脚本也可以封装为专门的 MCP 工具，继续由 Java agent 调用。

此文描述 Python 执行的接入方案；本次只实现附件对象存储，没有开放脚本执行工具。

## 删除 SKILL 与版本

在 SKILL 库选中条目后，快速编辑页提供“删除 SKILL”和“删除所选版本”，确认后执行。
接口分别为 `DELETE /api/v1/skills/{skillId}` 和
`DELETE /api/v1/skills/{skillId}/versions/{versionId}`，成功返回 204。
若智能体仍有绑定，返回 409 和引用它的智能体名称；须先解除或更换绑定。
资源不存在、已删除或版本不属于指定 SKILL 时返回 404。

删除以 status=deleted 标记失效，从列表、版本历史、下载及新绑定中移除，保留正文、
校验值与附件，已创建任务仍可加载固定版本。删除最新版后 latest_version_id 指向剩余的
最新已发布版本；若没有已发布版本则置空并转为 draft。新版本号继续递增，不复用已删除编号。
删除整个 SKILL 后所有版本均失效，其名称仍保留，不自动释放给同名新建条目。
当前未实现用户身份与权限检查，后续在内网统一登录中为编辑及删除接口增加管理员授权。
