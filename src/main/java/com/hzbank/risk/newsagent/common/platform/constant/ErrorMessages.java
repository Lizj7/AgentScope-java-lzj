package com.hzbank.risk.newsagent.common.platform.constant;

/** 统一维护中文错误消息，接口代码和技术协议字段保持原契约。 */
public final class ErrorMessages {

    /** 人工交互字段前缀。 */
    public static final String HUMAN_INTERACTION_FIELD = "人工交互字段 ";

    /** 创建模型响应不正确。 */
    public static final String INVALID_SKILL_CREATOR_RESPONSE = "SKILL 创建模型响应不正确：";

    /** 工作流转换结果序列化失败。 */
    public static final String WORKFLOW_TRANSITION_SERIALIZATION_FAILED = "序列化工作流转换结果失败";

    /** SKILL 标识参数缺失。 */
    public static final String SKILL_ID_REQUIRED = "必填参数 skillId 缺失或为空";

    /** 会话快照中的 SKILL 不存在。 */
    public static final String PINNED_SKILL_NOT_FOUND = "会话快照中不存在此 SKILL：";

    /** 固定版本 SKILL 中的资源不存在。 */
    public static final String PINNED_RESOURCE_NOT_FOUND = "固定版本 SKILL 中不存在此资源：";

    /** Python 启动占位符不支持 Java MCP 服务。 */
    public static final String PYTHON_MCP_PLACEHOLDER_UNSUPPORTED =
            "不支持 MCP 占位符 {python}，业务 MCP 服务必须使用 Java";

    /** MCP 连接诊断不返回可能包含凭据的供应商错误。 */
    public static final String MCP_CONNECTION_CHECK = "请检查服务地址、网络、白名单和认证配置";

    /** 未预期异常的统一用户提示。 */
    public static final String INTERNAL_ERROR = "系统处理失败，请稍后重试";

    /** 请求地址未匹配到接口或静态资源。 */
    public static final String ENDPOINT_NOT_FOUND = "请求的接口或资源不存在";

    /** 创建业务对象并返回处理结果。 */
    private ErrorMessages() {}

    /** MCP_PLATFORM_BASE_URL 必须为不含凭据的 HTTP(S) 服务地址。 */
    public static final String MCP_PLATFORM_BASE_URL_MUST_BE_AN_HTTP_S_ORIGIN_WITHOUT_CREDENTIALS =
            "MCP_PLATFORM_BASE_URL 必须为不含凭据的 HTTP(S) 服务地址";

    /** 必须配置 MCP_PLATFORM_DATA_TOKEN。 */
    public static final String MCP_PLATFORM_DATA_TOKEN_IS_REQUIRED = "必须配置 MCP_PLATFORM_DATA_TOKEN";

    /** 平台数据接口暂时不可用。 */
    public static final String PLATFORM_DATA_API_UNAVAILABLE = "平台数据接口暂时不可用";

    /** 平台数据接口返回了空响应。 */
    public static final String PLATFORM_DATA_API_RETURNED_AN_EMPTY_RESPONSE = "平台数据接口返回了空响应";

    /** 数据查询参数不正确。 */
    public static final String INVALID_DATA_QUERY_PARAMETERS = "数据查询参数不正确";

    /** 平台数据接口请求失败。 */
    public static final String PLATFORM_DATA_API_REQUEST_FAILED = "平台数据接口请求失败";

    /** 尚未配置 LLM_API_KEY 或兼容的 DEEPSEEK_API_KEY。 */
    public static final String LLM_API_KEY_OR_LEGACY_DEEPSEEK_API_KEY_IS_NOT_CONFIGURED =
            "尚未配置 LLM_API_KEY 或兼容的 DEEPSEEK_API_KEY";

    /** response.action 必须为 confirmed、amended、excluded 或 retry。 */
    public static final String RESPONSE_ACTION_MUST_BE_CONFIRMED_AMENDED_EXCLUDED_OR_RETRY =
            "response.action 必须为 confirmed、amended、excluded 或 retry";

    /** response.comment 不能超过 2000 个字符。 */
    public static final String RESPONSE_COMMENT_MUST_NOT_EXCEED_2000_CHARACTERS =
            "response.comment 不能超过 2000 个字符";

    /** response.confirmed_data 必须是对象。 */
    public static final String RESPONSE_CONFIRMED_DATA_MUST_BE_AN_OBJECT =
            "response.confirmed_data 必须是对象";

    /** 人工交互请求必须是对象。 */
    public static final String HUMAN_INTERACTION_REQUEST_MUST_BE_AN_OBJECT = "人工交互请求必须是对象";

    /** 不支持的人工交互类型：。 */
    public static final String UNSUPPORTED_INTERACTION_TYPE = "不支持的人工交互类型：";

    /** 人工交互数据必须是对象。 */
    public static final String HUMAN_INTERACTION_DATA_MUST_BE_AN_OBJECT = "人工交互数据必须是对象";

    /** 客户关系审核至少需要一个候选项。 */
    public static final String CUSTOMER_RELATION_REVIEW_REQUIRES_AT_LEAST_ONE_CANDIDATE =
            "客户关系审核至少需要一个候选项";

    /** 必须提供 response.confirmed_data.confirmed_subject。 */
    public static final String RESPONSE_CONFIRMED_DATA_CONFIRMED_SUBJECT_IS_REQUIRED =
            "必须提供 response.confirmed_data.confirmed_subject";

    /** 为必填项。 */
    public static final String IS_REQUIRED = "为必填项";

    /** 智能体运行租约已过期，请从 Java 检查点重试。 */
    public static final String AGENT_RUNTIME_LEASE_EXPIRED_RETRY_FROM_THE_JAVA_CHECKPOINT =
            "智能体运行租约已过期，请从 Java 检查点重试";

    /** 加载固定版本 SKILL 时必须指定运行会话标识。 */
    public static final String RUNTIME_SESSION_ID_IS_REQUIRED_FOR_PINNED_SKILLS =
            "加载固定版本 SKILL 时必须指定运行会话标识";

    /** 会话固定版本 SKILL 仓库为只读状态。 */
    public static final String SESSION_PINNED_SKILL_REPOSITORY_IS_READ_ONLY =
            "会话固定版本 SKILL 仓库为只读状态";

    /** MCP 服务“。 */
    public static final String MCP = "MCP 服务“";

    /** ”未配置 stdio 命令。 */
    public static final String HAS_NO_STDIO_COMMAND = "”未配置 stdio 命令";

    /** ”未配置 HTTP 地址。 */
    public static final String HAS_NO_HTTP_URL = "”未配置 HTTP 地址";

    /** 不支持的 MCP 传输方式：。 */
    public static final String UNSUPPORTED_MCP_TRANSPORT = "不支持的 MCP 传输方式：";

    /** 缺少 MCP 环境变量：PLATFORM_DATA_API_TOKEN。 */
    public static final String MISSING_MCP_ENVIRONMENT_VARIABLES_PLATFORM_DATA_API_TOKEN =
            "缺少 MCP 环境变量：PLATFORM_DATA_API_TOKEN";

    /** 缺少 MCP 环境变量：。 */
    public static final String MISSING_MCP_ENVIRONMENT_VARIABLES = "缺少 MCP 环境变量：";

    /** 必填参数 path 缺失或为空。 */
    public static final String MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH = "必填参数 path 缺失或为空";

    /** SKILL 资源路径必须使用正斜杠。 */
    public static final String SKILL_RESOURCE_PATH_MUST_USE_FORWARD_SLASHES = "SKILL 资源路径必须使用正斜杠";

    /** SKILL 资源路径必须是相对路径。 */
    public static final String SKILL_RESOURCE_PATH_MUST_BE_RELATIVE = "SKILL 资源路径必须是相对路径";

    /** SKILL 资源路径超出了包根目录。 */
    public static final String SKILL_RESOURCE_PATH_ESCAPES_THE_PACKAGE_ROOT = "SKILL 资源路径超出了包根目录";

    /** 序列化 AgentScope Java 状态失败。 */
    public static final String UNABLE_TO_SERIALIZE_AGENTSCOPE_JAVA_STATE =
            "序列化 AgentScope Java 状态失败";

    /** 检查点的会话标识与请求不匹配。 */
    public static final String CHECKPOINT_SESSION_IDENTITY_DOES_NOT_MATCH_THE_REQUEST =
            "检查点的会话标识与请求不匹配";

    /** 检查点的用户标识不正确。 */
    public static final String CHECKPOINT_USER_IDENTITY_IS_INVALID = "检查点的用户标识不正确";

    /** 此检查点并非由 AgentScope Java 创建，无法恢复。 */
    public static final String CHECKPOINT_WAS_NOT_CREATED_BY_AGENTSCOPE_JAVA_AND_CANNOT_BE_RESUMED =
            "此检查点并非由 AgentScope Java 创建，无法恢复";

    /** 不支持此 AgentScope Java 检查点版本。 */
    public static final String UNSUPPORTED_AGENTSCOPE_JAVA_CHECKPOINT_VERSION =
            "不支持此 AgentScope Java 检查点版本";

    /** 生成 SKILL 缓存失败。 */
    public static final String UNABLE_TO_MATERIALIZE_SKILL_CACHE = "生成 SKILL 缓存失败";

    /** 运行快照中的 SKILL 名称重复：。 */
    public static final String DUPLICATE_SKILL_NAME_IN_RUNTIME_SNAPSHOT = "运行快照中的 SKILL 名称重复：";

    /** 生成运行 SKILL 快照失败。 */
    public static final String UNABLE_TO_MATERIALIZE_RUNTIME_SKILL_SNAPSHOT = "生成运行 SKILL 快照失败";

    /** 缓存 SKILL 包的校验值不匹配：。 */
    public static final String CACHED_SKILL_PACKAGE_CHECKSUM_MISMATCH = "缓存 SKILL 包的校验值不匹配：";

    /** 缓存 SKILL 资源不匹配：。 */
    public static final String CACHED_SKILL_RESOURCE_MISMATCH = "缓存 SKILL 资源不匹配：";

    /** 缓存的 SKILL 包不完整：。 */
    public static final String INCOMPLETE_CACHED_SKILL_PACKAGE = "缓存的 SKILL 包不完整：";

    /** 运行 SKILL 快照不可修改：。 */
    public static final String RUNTIME_SKILL_SNAPSHOT_IS_IMMUTABLE = "运行 SKILL 快照不可修改：";

    /** 运行 SKILL 快照不正确：。 */
    public static final String INVALID_RUNTIME_SKILL_SNAPSHOT = "运行 SKILL 快照不正确：";

    /** SKILL 资源路径为保留路径：。 */
    public static final String SKILL_RESOURCE_PATH_IS_RESERVED = "SKILL 资源路径为保留路径：";

    /** 无效参数：。 */
    public static final String INVALID = "无效参数：";

    /** 路径超出了配置的运行目录。 */
    public static final String PATH_ESCAPES_CONFIGURED_RUNTIME_ROOT = "路径超出了配置的运行目录";

    /** SHA-256 算法不可用。 */
    public static final String SHA_256_IS_UNAVAILABLE = "SHA-256 算法不可用";

    /** 工作流检查点不可用。 */
    public static final String WORKFLOW_CHECKPOINT_IS_UNAVAILABLE = "工作流检查点不可用";

    /** 工作流检查点不正确。 */
    public static final String WORKFLOW_CHECKPOINT_IS_INVALID = "工作流检查点不正确";

    /** 序列化运行数据失败。 */
    public static final String UNABLE_TO_SERIALIZE_RUNTIME_VALUE = "序列化运行数据失败";

    /** 未知的业务 MCP 服务：。 */
    public static final String UNKNOWN_BUSINESS_MCP_SERVER = "未知的业务 MCP 服务：";

    /** 指定的 MCP 服务模式不可用。 */
    public static final String VALIDATED_MCP_SERVER_MODE_IS_UNAVAILABLE = "指定的 MCP 服务模式不可用";

    /** 参数“。 */
    public static final String ARGUMENT = "参数“";

    /** ”必须是字符串。 */
    public static final String MUST_BE_A_STRING = "”必须是字符串";

    /** ”必须是整数。 */
    public static final String MUST_BE_AN_INTEGER = "”必须是整数";

    /** ”必须是 32 位范围内的整数。 */
    public static final String MUST_BE_AN_INTEGER_IN_THE_32_BIT_RANGE = "”必须是 32 位范围内的整数";

    /** ”必须是字符串数组。 */
    public static final String MUST_BE_AN_ARRAY_OF_STRINGS = "”必须是字符串数组";

    /** ”只能包含字符串。 */
    public static final String MUST_CONTAIN_ONLY_STRINGS = "”只能包含字符串";

    /** 序列化 MCP 工具结果失败。 */
    public static final String UNABLE_TO_SERIALIZE_MCP_TOOL_RESULT = "序列化 MCP 工具结果失败";

    /** 附件不能超过 20 MB。 */
    public static final String ATTACHMENT_EXCEEDS_THE_20_MB_LIMIT = "附件不能超过 20 MB";

    /** SKILL 附件校验值不匹配。 */
    public static final String SKILL_ATTACHMENT_CHECKSUM_MISMATCH = "SKILL 附件校验值不匹配";

    /** 已保存的工作流阶段“。 */
    public static final String PERSISTED_WORKFLOW_STAGE = "已保存的工作流阶段“";

    /** ”不在工作流定义中。 */
    public static final String IS_NOT_IN_THE_WORKFLOW_SPEC = "”不在工作流定义中";

    /** 必须提供 YAML 前置元数据。 */
    public static final String YAML_FRONTMATTER_IS_REQUIRED = "必须提供 YAML 前置元数据";

    /** YAML 格式不正确：。 */
    public static final String INVALID_YAML = "YAML 格式不正确：";

    /** 总控 SKILL 必须声明 workflow 工作流。 */
    public static final String ORCHESTRATOR_SKILL_MUST_DEFINE_A_WORKFLOW_MANIFEST =
            "总控 SKILL 必须声明 workflow 工作流";

    /** 版本号必须大于或等于 1。 */
    public static final String VERSION_MUST_BE_AT_LEAST_1 = "版本号必须大于或等于 1";

    /** 工作流必须至少定义一个阶段。 */
    public static final String WORKFLOW_MUST_DEFINE_AT_LEAST_ONE_STAGE = "工作流必须至少定义一个阶段";

    /** 阶段编码只能使用小写字母、数字和下划线。 */
    public static final String STAGE_CODES_MUST_USE_LOWERCASE_LETTERS_DIGITS_AND_UNDERSCORES =
            "阶段编码只能使用小写字母、数字和下划线";

    /** 后续阶段不能重复。 */
    public static final String NEXT_STAGE_TARGETS_MUST_BE_UNIQUE = "后续阶段不能重复";

    /** 初始阶段“。 */
    public static final String INITIAL_STAGE = "初始阶段“";

    /** ”未定义。 */
    public static final String IS_NOT_DEFINED = "”未定义";

    /** 阶段“。 */
    public static final String STAGE = "阶段“";

    /** ”引用了未定义的后续阶段：。 */
    public static final String REFERENCES_UNDEFINED_NEXT_STAGES = "”引用了未定义的后续阶段：";

    /** 结束阶段“。 */
    public static final String TERMINAL_STAGE = "结束阶段“";

    /** ”不能定义后续阶段。 */
    public static final String CANNOT_DEFINE_NEXT_STAGES = "”不能定义后续阶段";

    /** 非结束阶段“。 */
    public static final String NON_TERMINAL_STAGE = "非结束阶段“";

    /** ”必须定义后续阶段。 */
    public static final String MUST_DEFINE_A_NEXT_STAGE = "”必须定义后续阶段";

    /** 工作流必须至少定义一个结束阶段。 */
    public static final String WORKFLOW_MUST_DEFINE_AT_LEAST_ONE_TERMINAL_STAGE = "工作流必须至少定义一个结束阶段";

    /** 工作流包含无法到达的阶段：。 */
    public static final String WORKFLOW_CONTAINS_UNREACHABLE_STAGES = "工作流包含无法到达的阶段：";

    /** 依赖名称不能为空。 */
    public static final String REQUIREMENT_NAMES_CANNOT_BE_EMPTY = "依赖名称不能为空";

    /** 依赖名称不能重复。 */
    public static final String REQUIREMENT_NAMES_MUST_BE_UNIQUE = "依赖名称不能重复";

    /** 存在未知字段：。 */
    public static final String UNKNOWN_FIELDS = "存在未知字段：";

    /** 必须是对象。 */
    public static final String MUST_BE_AN_OBJECT = "必须是对象";

    /** 对象的键必须是字符串。 */
    public static final String OBJECT_KEYS_MUST_BE_STRINGS = "对象的键必须是字符串";

    /** 必须是数组。 */
    public static final String MUST_BE_AN_ARRAY = "必须是数组";

    /** 数组元素必须是字符串。 */
    public static final String ARRAY_VALUES_MUST_BE_STRINGS = "数组元素必须是字符串";

    /** 必须是非空字符串。 */
    public static final String MUST_BE_A_NON_EMPTY_STRING = "必须是非空字符串";

    /** 必须是整数。 */
    public static final String MUST_BE_AN_INTEGER_89 = "必须是整数";

    /** 必须是布尔值。 */
    public static final String MUST_BE_A_BOOLEAN = "必须是布尔值";

    /** SKILL 创建模型调用失败。 */
    public static final String SKILL_CREATOR_MODEL_CALL_FAILED = "SKILL 创建模型调用失败";

    /** 建议名称不正确。 */
    public static final String SUGGESTED_NAME_IS_INVALID = "建议名称不正确";

    /** 建议 SKILL 类型不正确。 */
    public static final String SUGGESTED_SKILL_TYPE_IS_INVALID = "建议 SKILL 类型不正确";

    /** 就绪度必须是整数。 */
    public static final String READINESS_MUST_BE_AN_INTEGER = "就绪度必须是整数";

    /** 就绪度必须介于 0 和 100 之间。 */
    public static final String READINESS_MUST_BE_BETWEEN_0_AND_100 = "就绪度必须介于 0 和 100 之间";

    /** 响应必须是 JSON 对象。 */
    public static final String RESPONSE_IS_NOT_A_JSON_OBJECT = "响应必须是 JSON 对象";

    /** SKILL 创建模型返回的 JSON 格式不正确。 */
    public static final String SKILL_CREATOR_RETURNED_INVALID_JSON = "SKILL 创建模型返回的 JSON 格式不正确";

    /** 必须是数组。 */
    public static final String MUST_BE_AN_ARRAY_98 = "必须是数组";

    /** 必须包含字符串。 */
    public static final String MUST_CONTAIN_STRINGS = "必须包含字符串";

    /** 必须是数组。 */
    public static final String MUST_BE_AN_ARRAY_100 = "必须是数组";

    /** 必须是非空字符串。 */
    public static final String MUST_BE_A_NON_EMPTY_STRING_101 = "必须是非空字符串";

    /** ZIP 包不能超过 120 MB。 */
    public static final String ZIP_EXCEEDS_THE_120_MB_LIMIT = "ZIP 包不能超过 120 MB";

    /** ZIP 条目数量不能超过 1000 个。 */
    public static final String ZIP_CONTAINS_TOO_MANY_ENTRIES_MAXIMUM_1000 = "ZIP 条目数量不能超过 1000 个";

    /** ZIP 路径必须使用正斜杠。 */
    public static final String ZIP_PATHS_MUST_USE_FORWARD_SLASHES = "ZIP 路径必须使用正斜杠";

    /** ZIP 中存在重复路径、链接或不支持的条目。 */
    public static final String ZIP_CONTAINS_DUPLICATE_PATHS_LINKS_OR_UNSUPPORTED_ENTRIES =
            "ZIP 中存在重复路径、链接或不支持的条目";

    /** ZIP 单文件不能超过 20 MB，解压总大小不能超过 100 MB。 */
    public static final String ZIP_EXCEEDS_THE_20_MB_PER_FILE_OR_100_MB_UNPACKED_LIMIT =
            "ZIP 单文件不能超过 20 MB，解压总大小不能超过 100 MB";

    /** ZIP 条目不完整或校验值不正确。 */
    public static final String ZIP_ENTRY_IS_TRUNCATED_OR_HAS_AN_INVALID_CHECKSUM =
            "ZIP 条目不完整或校验值不正确";

    /** ZIP 包为空。 */
    public static final String ZIP_IS_EMPTY = "ZIP 包为空";

    /** SKILL.md 文件过大。 */
    public static final String SKILL_MD_IS_TOO_LARGE = "SKILL.md 文件过大";

    /** SKILL.md 不能超过 200000 个字符。 */
    public static final String SKILL_MD_EXCEEDS_200000_CHARACTERS = "SKILL.md 不能超过 200000 个字符";

    /** SKILL.md 必须包含带 name 和 description 的 YAML 前置元数据。 */
    public static final String SKILL_MD_REQUIRES_YAML_FRONTMATTER_WITH_NAME_AND_DESCRIPTION =
            "SKILL.md 必须包含带 name 和 description 的 YAML 前置元数据";

    /** SKILL.md 前置元数据必须是键值映射。 */
    public static final String SKILL_MD_FRONTMATTER_MUST_BE_A_MAPPING = "SKILL.md 前置元数据必须是键值映射";

    /** SKILL.md 必须包含有效名称和不超过 2000 个字符的描述。 */
    public static final String
            SKILL_MD_REQUIRES_A_VALID_NAME_AND_A_DESCRIPTION_OF_AT_MOST_2000_CHARACTERS =
                    "SKILL.md 必须包含有效名称和不超过 2000 个字符的描述";

    /** SKILL.md 中的 skill_type 不正确。 */
    public static final String INVALID_SKILL_TYPE_IN_SKILL_MD = "SKILL.md 中的 skill_type 不正确";

    /** ZIP 必须且只能包含一个 SKILL 包。 */
    public static final String ZIP_MUST_CONTAIN_A_SINGLE_SKILL_PACKAGE = "ZIP 必须且只能包含一个 SKILL 包";

    /** SKILL.md 路径存在冲突。 */
    public static final String CONFLICTING_SKILL_MD_PATH = "SKILL.md 路径存在冲突";

    /** SKILL ZIP 包不正确，请检查压缩包、路径和前置元数据。 */
    public static final String INVALID_SKILL_ZIP_MALFORMED_ARCHIVE_PATH_OR_FRONTMATTER =
            "SKILL ZIP 包不正确，请检查压缩包、路径和前置元数据";

    /** ZIP 中的文件和目录路径存在冲突。 */
    public static final String ZIP_HAS_CONFLICTING_FILE_AND_DIRECTORY_PATHS = "ZIP 中的文件和目录路径存在冲突";

    /** ZIP 根目录或唯一的顶层目录中必须包含 SKILL.md。 */
    public static final String
            ZIP_REQUIRES_SKILL_MD_AT_ITS_ROOT_OR_INSIDE_A_SINGLE_TOP_LEVEL_FOLDER =
                    "ZIP 根目录或唯一的顶层目录中必须包含 SKILL.md";

    /** SKILL 包超过 100 MB 或 1000 个资源的限制。 */
    public static final String SKILL_PACKAGE_EXCEEDS_THE_100_MB_OR_1000_ENTRY_LIMIT =
            "SKILL 包超过 100 MB 或 1000 个资源的限制";

    /** 导出 SKILL 包失败。 */
    public static final String UNABLE_TO_EXPORT_SKILL_PACKAGE = "导出 SKILL 包失败";

    /** SKILL 前置元数据必须是键值映射。 */
    public static final String SKILL_FRONTMATTER_MUST_BE_A_MAPPING = "SKILL 前置元数据必须是键值映射";

    /** SKILL 前置元数据格式不正确。 */
    public static final String INVALID_SKILL_FRONTMATTER = "SKILL 前置元数据格式不正确";

    /** SKILL 描述编码失败。 */
    public static final String SKILL_DESCRIPTION_CANNOT_BE_ENCODED = "SKILL 描述编码失败";

    /** 不支持的资源类型。 */
    public static final String UNSUPPORTED_RESOURCE_TYPE = "不支持的资源类型";

    /** 资源必须是以下目录中的安全文本文件：。 */
    public static final String RESOURCE_PATH_MUST_BE_A_SAFE_TEXT_FILE_UNDER = "资源必须是以下目录中的安全文本文件：";

    /** 资源路径必须是安全的相对路径。 */
    public static final String RESOURCE_PATH_MUST_BE_A_SAFE_RELATIVE_PATH = "资源路径必须是安全的相对路径";

    /** 资源路径不正确：。 */
    public static final String INVALID_RESOURCE_PATH = "资源路径不正确：";

    /** 资源必须位于以下目录：。 */
    public static final String RESOURCE_MUST_BE_UNDER = "资源必须位于以下目录：";

    /** 文本内容必须使用有效的 UTF-8 编码。 */
    public static final String TEXT_CONTENT_MUST_BE_VALID_UTF_8 = "文本内容必须使用有效的 UTF-8 编码";

    /** 所选模型不在 LLM_MODELS 可用列表中：。 */
    public static final String SELECTED_MODEL_IS_NOT_AVAILABLE_IN_LLM_MODELS =
            "所选模型不在 LLM_MODELS 可用列表中：";

    /** 此运行任务已失效，会话标识：。 */
    public static final String RUNTIME_EXECUTION_IS_NO_LONGER_CURRENT_FOR_SESSION =
            "此运行任务已失效，会话标识：";

    /** MCP 服务不存在。 */
    public static final String MCP_SERVER_NOT_FOUND = "MCP 服务不存在";

    /** MCP 连接失败：。 */
    public static final String MCP_CONNECTION_FAILED = "MCP 连接失败：";

    /** 当前模式下禁止创建新的 Java 会话：。 */
    public static final String NEW_JAVA_SESSIONS_ARE_DISABLED_IN = "当前模式下禁止创建新的 Java 会话：";

    /** 模式。 */
    public static final String MODE = "模式";

    /** 智能体会话不存在。 */
    public static final String AGENT_SESSION_NOT_FOUND = "智能体会话不存在";

    /** 只能重试失败的会话。 */
    public static final String ONLY_A_FAILED_SESSION_CAN_BE_RETRIED = "只能重试失败的会话";

    /** 会话已终止，无法停止。 */
    public static final String SESSION_IS_ALREADY_TERMINATED = "会话已终止，无法停止";

    /** 工作流已处于结束阶段。 */
    public static final String WORKFLOW_IS_ALREADY_AT_A_TERMINAL_STAGE = "工作流已处于结束阶段";

    /** 待处理的人工交互不存在。 */
    public static final String PENDING_INTERACTION_NOT_FOUND = "待处理的人工交互不存在";

    /** 此人工交互已经处理。 */
    public static final String INTERACTION_HAS_ALREADY_BEEN_HANDLED = "此人工交互已经处理";

    /** 响应必须是对象。 */
    public static final String RESPONSE_MUST_BE_AN_OBJECT = "响应必须是对象";

    /** 智能体不存在。 */
    public static final String AGENT_NOT_FOUND = "智能体不存在";

    /** 智能体检查点不可用。 */
    public static final String AGENT_CHECKPOINT_IS_UNAVAILABLE = "智能体检查点不可用";

    /** SKILL 不存在。 */
    public static final String SKILL_NOT_FOUND = "SKILL 不存在";

    /** 智能体运行记录不存在。 */
    public static final String AGENT_RUN_NOT_FOUND = "智能体运行记录不存在";

    /** 资源不能超过 1 MB。 */
    public static final String RESOURCE_EXCEEDS_THE_1_MB_LIMIT = "资源不能超过 1 MB";

    /** 此路径或其父路径已被其他资源使用。 */
    public static final String A_RESOURCE_ALREADY_USES_THIS_PATH_OR_A_PARENT_PATH =
            "此路径或其父路径已被其他资源使用";

    /** SKILL 包超出了资源数量或大小限制。 */
    public static final String SKILL_PACKAGE_EXCEEDS_ITS_RESOURCE_LIMIT = "SKILL 包超出了资源数量或大小限制";

    /** 媒体类型不正确。 */
    public static final String INVALID_MEDIA_TYPE = "媒体类型不正确";

    /** 此路径已被其他资源使用。 */
    public static final String A_RESOURCE_ALREADY_USES_THIS_PATH = "此路径已被其他资源使用";

    /** 资源不存在。 */
    public static final String RESOURCE_NOT_FOUND = "资源不存在";

    /** 构建会话已发布。 */
    public static final String BUILDER_SESSION_WAS_ALREADY_PUBLISHED = "构建会话已发布";

    /** SKILL“。 */
    public static final String SKILL = "SKILL“";

    /** ”已经存在。 */
    public static final String ALREADY_EXISTS = "”已经存在";

    /** 导入包的名称和类型必须与现有 SKILL 一致。 */
    public static final String PACKAGE_NAME_AND_TYPE_MUST_MATCH_THE_EXISTING_SKILL =
            "导入包的名称和类型必须与现有 SKILL 一致";

    /** 已发布的构建会话为只读状态。 */
    public static final String PUBLISHED_BUILDER_SESSION_IS_READ_ONLY = "已发布的构建会话为只读状态";

    /** mcp_server_ids 不能包含空值。 */
    public static final String MCP_SERVER_IDS_CANNOT_CONTAIN_EMPTY_VALUES = "mcp_server_ids 不能包含空值";

    /** mcp_server_ids 不能包含重复值。 */
    public static final String MCP_SERVER_IDS_CANNOT_CONTAIN_DUPLICATE_VALUES =
            "mcp_server_ids 不能包含重复值";

    /** SKILL 草稿不存在。 */
    public static final String SKILL_DRAFT_NOT_FOUND = "SKILL 草稿不存在";

    /** SKILL 不存在。 */
    public static final String SKILL_NOT_FOUND_161 = "SKILL 不存在";

    /** SKILL 版本不存在。 */
    public static final String SKILL_VERSION_NOT_FOUND = "SKILL 版本不存在";

    /** 附件不存在。 */
    public static final String ATTACHMENT_NOT_FOUND = "附件不存在";

    /** SKILL 不存在。 */
    public static final String SKILL_NOT_FOUND_164 = "SKILL 不存在";

    /** 并发创建 SKILL 版本发生冲突，请重试。 */
    public static final String CONCURRENT_SKILL_VERSION_CREATION_CONFLICT = "并发创建 SKILL 版本发生冲突，请重试";

    /** 智能体“。 */
    public static final String AGENT = "智能体“";

    /** 每个 SKILL 只能绑定一个版本。 */
    public static final String ONLY_ONE_VERSION_PER_SKILL_CAN_BE_BOUND = "每个 SKILL 只能绑定一个版本";

    /** 传输方式必须为 stdio 或 http。 */
    public static final String TRANSPORT_MUST_BE_STDIO_OR_HTTP = "传输方式必须为 stdio 或 http";

    /** stdio MCP 必须配置启动命令。 */
    public static final String STDIO_MCP_REQUIRES_COMMAND = "stdio MCP 必须配置启动命令";

    /** HTTP MCP 必须配置服务地址。 */
    public static final String HTTP_MCP_REQUIRES_URL = "HTTP MCP 必须配置服务地址";

    /** MCP 参数必须通过 env_refs_json 引用密钥。 */
    public static final String MCP_ARGUMENTS_MUST_REFERENCE_SECRETS_THROUGH_ENV_REFS_JSON =
            "MCP 参数必须通过 env_refs_json 引用密钥";

    /** MCP 地址不能包含凭据或敏感查询参数。 */
    public static final String MCP_URL_MUST_NOT_CONTAIN_CREDENTIALS_OR_SECRET_QUERY_VALUES =
            "MCP 地址不能包含凭据或敏感查询参数";

    /** 必须使用环境变量引用。 */
    public static final String MUST_CONTAIN_ENVIRONMENT_VARIABLE_REFERENCES = "必须使用环境变量引用";

    /** 不能包含空值。 */
    public static final String CANNOT_CONTAIN_EMPTY_VALUES = "不能包含空值";

    /** 不能包含重复值。 */
    public static final String CANNOT_CONTAIN_DUPLICATE_VALUES = "不能包含重复值";

    /** SKILL 不存在。 */
    public static final String SKILL_NOT_FOUND_176 = "SKILL 不存在";

    /** 智能体未启用。 */
    public static final String AGENT_IS_NOT_ACTIVE = "智能体未启用";

    /** 会话绑定快照不正确。 */
    public static final String SESSION_BINDING_SNAPSHOT_IS_INVALID = "会话绑定快照不正确";

    /** 会话快照中存在重复的智能体配置。 */
    public static final String SESSION_SNAPSHOT_CONTAINS_DUPLICATE_AGENT_CONFIGURATION =
            "会话快照中存在重复的智能体配置";

    /** 会话智能体快照不匹配。 */
    public static final String SESSION_AGENT_SNAPSHOT_MISMATCH = "会话智能体快照不匹配";

    /** 会话智能体快照中的 max_iterations 不正确。 */
    public static final String SESSION_AGENT_SNAPSHOT_HAS_INVALID_MAX_ITERATIONS =
            "会话智能体快照中的 max_iterations 不正确";

    /** 会话中的 SKILL 版本不可用：。 */
    public static final String SESSION_SKILL_VERSION_IS_UNAVAILABLE = "会话中的 SKILL 版本不可用：";

    /** 会话中的 SKILL 角色不正确：。 */
    public static final String INVALID_SESSION_SKILL_ROLE = "会话中的 SKILL 角色不正确：";

    /** 会话 SKILL 快照不匹配：。 */
    public static final String SESSION_SKILL_SNAPSHOT_MISMATCH = "会话 SKILL 快照不匹配：";

    /** 绑定快照中的 MCP 服务未启用：。 */
    public static final String PINNED_MCP_SERVER_IS_NOT_ACTIVE = "绑定快照中的 MCP 服务未启用：";

    /** 会话中的 MCP 服务不可用：。 */
    public static final String SESSION_MCP_SERVER_IS_UNAVAILABLE = "会话中的 MCP 服务不可用：";

    /** 会话快照缺少以下字段：。 */
    public static final String SESSION_SNAPSHOT_IS_MISSING = "会话快照缺少以下字段：";

    /** 轮次以工具调用结束但未派发任何工具（疑似迭代耗尽截断）。 */
    public static final String TURN_ENDED_ON_UNDISPATCHED_TOOL_CALL =
            "轮次以工具调用结束但未派发任何工具，疑似迭代耗尽导致落库调用被截断";

    /** 会话快照中存在重复项：。 */
    public static final String SESSION_SNAPSHOT_CONTAINS_DUPLICATE = "会话快照中存在重复项：";

    /** 智能体必须绑定且只能绑定一个总控 SKILL。 */
    public static final String AGENT_REQUIRES_EXACTLY_ONE_ORCHESTRATOR_SKILL =
            "智能体必须绑定且只能绑定一个总控 SKILL";

    /** 聊天会话不存在。 */
    public static final String CHAT_CONVERSATION_NOT_FOUND = "聊天会话不存在";

    /** 构建器发布时必须使用已发布的 SKILL。 */
    public static final String BUILDER_PUBLICATION_REQUIRES_A_PUBLISHED_SKILL =
            "构建器发布时必须使用已发布的 SKILL";

    /** 数据库中的 JSON 数据格式不正确。 */
    public static final String INVALID_JSON_STORED_IN_DATABASE = "数据库中的 JSON 数据格式不正确";

    /** 序列化数据库 JSON 数据失败。 */
    public static final String UNABLE_TO_SERIALIZE_JSON_DATABASE_VALUE = "序列化数据库 JSON 数据失败";

    /** 数据库字段应为 JSON 对象。 */
    public static final String EXPECTED_A_JSON_OBJECT_COLUMN = "数据库字段应为 JSON 对象";

    /** 数据库字段应为 JSON 数组。 */
    public static final String EXPECTED_A_JSON_ARRAY_COLUMN = "数据库字段应为 JSON 数组";

    /** 工作流定义不正确。 */
    public static final String INVALID_WORKFLOW = "工作流定义不正确";

    /** 请求内容格式不正确。 */
    public static final String INVALID_REQUEST_BODY = "请求内容格式不正确";

    /** 上传超过单文件 120 MB 或单次请求 128 MB 的限制。 */
    public static final String UPLOAD_EXCEEDS_THE_120_MB_FILE_OR_128_MB_REQUEST_LIMIT =
            "上传超过单文件 120 MB 或单次请求 128 MB 的限制";

    /** 数据库操作失败。 */
    public static final String DATABASE_OPERATION_FAILED = "数据库操作失败";

    /** 数据库暂时不可用。 */
    public static final String DATABASE_UNAVAILABLE = "数据库暂时不可用";

    /** 必须指定业务日期，客户编号数量不能超过 500 个。 */
    public static final String AN_AS_OF_DATE_AND_AT_MOST_500_CUSTOMER_CODES_ARE_REQUIRED =
            "必须指定业务日期，客户编号数量不能超过 500 个";

    /** 银行授信来源数据不一致，请检查客户身份有效期、。 */
    public static final String BANK_CREDIT_SOURCE_DATA_IS_INCONSISTENT_CHECK_IDENTITY_VALIDITY =
            "银行授信来源数据不一致，请检查客户身份有效期、";

    /** 所属银行和授信金额是否非负，再进行筛查。 */
    public static final String BANK_OWNERSHIP_AND_NONNEGATIVE_FACILITY_AMOUNTS_BEFORE_SCREENING =
            "所属银行和授信金额是否非负，再进行筛查";

    /** 银行和客户编号不能为空，且不能超过 64 个字符。 */
    public static final String BANK_AND_CUSTOMER_CODES_MUST_BE_NONBLANK_AND_AT_MOST_64_CHARACTERS =
            "银行和客户编号不能为空，且不能超过 64 个字符";
}
