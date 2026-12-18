package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.agentscope.harness.agent.sandbox.SandboxState;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** OpenSandbox 沙箱的可序列化状态，承载重连所需的全部上下文。API Key 标记 @JsonIgnore，不参与序列化。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OpenSandboxState extends SandboxState {

    /** 沙箱 id；尚未创建时为 null。 */
    private String sandboxId;

    /** 创建沙箱时使用的镜像；重建时按此重放。 */
    private String image;

    /** 沙箱内的工作区根路径。 */
    private String workspaceRoot;

    /** OpenSandbox 服务端地址。 */
    private String domain;

    /** 传输协议：http 或 https。 */
    private String protocol;

    /** 是否由本适配层持有沙箱生命周期；false 表示外部注入，关闭时不销毁。 */
    private boolean sandboxOwned = true;

    /** 重建沙箱时重放的环境变量。 */
    private Map<String, String> environment = new LinkedHashMap<>();

    /** 重建沙箱时重放的扩展参数。 */
    private Map<String, String> extensions = new LinkedHashMap<>();

    /** 是否使用服务端代理访问沙箱内端口。 */
    private boolean useServerProxy;

    /** 重建沙箱时重放的存储卷挂载定义。 */
    private List<VolumeMount> volumes = new ArrayList<>();

    /** 沙箱溯源元数据（session_id / conversation_id / oper_no / agent_name）。 */
    private Map<String, String> metadata = new LinkedHashMap<>();

    /** API Key；仅运行时内存使用，标记 @JsonIgnore 严禁落库或随快照序列化。 */
    @JsonIgnore
    private String apiKey;

    /** 沙箱创建或重连成功回调；仅运行时使用，严禁随快照序列化。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<String> onSandboxCreated;

    /** 沙箱销毁回调；仅运行时使用，严禁随快照序列化。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<String> onSandboxDestroyed;

    /** OpenSandboxSandbox 实例回调；仅运行时使用，严禁随快照序列化，用于运行时持有沙箱引用以便续期。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Consumer<OpenSandboxSandbox> onSandboxReady;

    /** 沙箱到期时间（服务端续期 API 返回）；仅运行时使用，严禁随快照序列化。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private OffsetDateTime expiresAt;

    /** 上次续期时间戳；仅运行时使用，严禁随快照序列化。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Instant lastRenewalAt;

    /** 续期连续失败次数；仅运行时使用，严禁随快照序列化。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private int renewalFailures;

    /** 判断当前沙箱是否挂载了宿主机/NAS 持久化工作区（挂载场景关闭沙箱时严禁 rm -rf 破坏宿主机产物）。 */
    public boolean hasMountedWorkspace() {
        if (volumes == null || volumes.isEmpty()) {
            return false;
        }
        return volumes.stream().anyMatch(mount -> mount != null && mount.hasMountSpec());
    }
}
