package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.agentscope.harness.agent.sandbox.SandboxState;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    /** 重建沙箱时重放的资源提示（CPU、内存等）。 */
    private Map<String, String> resource = new LinkedHashMap<>();

    /** 重建沙箱时重放的入口命令覆盖项。 */
    private List<String> entrypoint;

    /** 重建沙箱时重放的扩展参数。 */
    private Map<String, String> extensions = new LinkedHashMap<>();

    /** 是否使用服务端代理访问沙箱内端口。 */
    private boolean useServerProxy;

    /** API Key；用于连接 OpenSandbox 服务端。 */
    private String apiKey;
}
