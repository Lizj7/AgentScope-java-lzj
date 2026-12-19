package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.agentscope.harness.agent.sandbox.SandboxClient;
import io.agentscope.harness.agent.sandbox.SandboxClientOptions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

/** OpenSandbox 沙箱客户端的配置项。 */
@Getter
@Setter
@EqualsAndHashCode(callSuper = false)
public class OpenSandboxClientOptions extends SandboxClientOptions {

    /** 相对工作根的只读探针路径，重建容器时按此清单检查。 */
    private List<String> requiredWorkspaceFiles = new ArrayList<>();

    /** 旧检查点缺省关闭挂载验证。 */
    private boolean verifyMountedWorkspace;

    /** 沙箱容器镜像。未设置时使用服务端默认镜像。 */
    private String image;

    /** OpenSandbox 服务端地址，例如 {@code sandbox.internal:8080}。未设置时回退到环境变量或默认值。 */
    private String domain;

    /** OpenSandbox API Key；仅运行时使用，不随快照持久化。 */
    private String apiKey;

    /** 传输协议：{@code http} 或 {@code https}。 */
    private String protocol = "http";

    /**
     * 沙箱内工作区根路径的绝对路径。
     *
     * 基类的 {@code getWorkspaceRoot()} 是无字段支撑的固定默认值实现，这里用子类字段遮蔽它：
     * Lombok 在子类生成的 getter 会按 Java 方法解析规则覆盖基类实现，使配置真正生效。
     */
    private String workspaceRoot = SandboxWorkspacePathResolver.normalizeWorkspaceRoot(null);

    /** 注入沙箱容器的环境变量。 */
    private Map<String, String> environment = new LinkedHashMap<>();

    /** 是否使用服务端代理访问沙箱内端口。 */
    private boolean useServerProxy;

    /**
     * 重建沙箱时重放的扩展参数
     */
    private Map<String, String> extensions = new LinkedHashMap<>();

    /** 创建沙箱时挂载的存储卷列表（内网 BatchSandbox PVC+subPath 或本地 Docker hostPath）。 */
    private List<VolumeMount> volumes = new ArrayList<>();

    /** 注入到 OpenSandbox 沙箱元数据中的溯源标签（session_id、conversation_id、oper_no、agent_name）。 */
    private Map<String, String> metadata = new LinkedHashMap<>();

    /** 沙箱创建或重连成功回调（仅运行时使用，不序列化），用于将 sandbox_id 实时写入会话表。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<String> onSandboxCreated;

    /** 沙箱销毁回调（仅运行时使用，不序列化），用于清空会话表中的 sandbox_id。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<String> onSandboxDestroyed;

    /** OpenSandboxSandbox 实例回调（仅运行时使用，不序列化），用于运行时持有沙箱引用以便续期。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<OpenSandboxSandbox> onSandboxReady;

    /** 返回后端类型判别符，固定为 {@code "opensandbox"}。 */
    @Override
    public String getType() {
        return "opensandbox";
    }

    /** 创建由 OpenSandbox 支撑的沙箱客户端，并绑定当前运行时配置项供沙箱句柄使用。 */
    @Override
    public SandboxClient<OpenSandboxClientOptions> createClient() {
        return new OpenSandboxClient(this);
    }

}
