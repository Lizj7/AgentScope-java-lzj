package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import io.agentscope.harness.agent.IsolationScope;
import io.agentscope.harness.agent.filesystem.spec.SandboxFilesystemSpec;
import io.agentscope.harness.agent.sandbox.SandboxClient;
import io.agentscope.harness.agent.sandbox.SandboxClientOptions;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import io.agentscope.harness.agent.sandbox.snapshot.NoopSnapshotSpec;
import io.agentscope.harness.agent.sandbox.snapshot.SandboxSnapshotSpec;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

/**
 * 面向 OpenSandbox 沙箱的文件系统规格，作为 HarnessAgent.Builder#filesystem 的入参。
 *
 * 配置通过 getOptions() 返回的 {@link OpenSandboxClientOptions} 设置；
 * 快照默认 NoopSnapshotSpec（不持久化），需持久化时走子类覆写的 snapshotSpec(...) 方法。
 */
@Getter
@Setter
@EqualsAndHashCode(callSuper = false)
public class OpenSandboxFilesystemSpec extends SandboxFilesystemSpec {

    /** 外部注入的沙箱客户端；非 null 时优先于 options.createClient()。 */
    private SandboxClient<?> client;

    /** 后端配置项，承载镜像、服务端地址、环境变量等所有 OpenSandbox 连接参数。 */
    private final OpenSandboxClientOptions options = new OpenSandboxClientOptions();

    /**
     * 快照策略；默认 NoopSnapshotSpec（不持久化）。
     * 注意：必须走子类覆写的 snapshotSpec(...) 设置，继承自基类的 fluent setter 只写基类字段，本字段不会同步。
     */
    private SandboxSnapshotSpec snapshotSpec = new NoopSnapshotSpec();

    /** harness 未显式提供工作区规格时使用的兜底默认值。 */
    private WorkspaceSpec defaultWorkspaceSpec = new WorkspaceSpec();

    /** 覆盖快照策略；同时写入基类与本子类字段，保证两处一致。传 null 表示关闭持久化。 */
    @Override
    public OpenSandboxFilesystemSpec snapshotSpec(SandboxSnapshotSpec snapshotSpec) {
        super.snapshotSpec(snapshotSpec);
        this.snapshotSpec = snapshotSpec;
        return this;
    }

    /** 设置默认工作区规格，仅在 harness 未提供时使用。 */
    public OpenSandboxFilesystemSpec workspaceSpec(WorkspaceSpec workspaceSpec) {
        this.defaultWorkspaceSpec = workspaceSpec;
        return this;
    }

    /** 返回实际使用的沙箱客户端：外部注入的优先，否则由 options 创建。 */
    @Override
    protected SandboxClient<?> createClient() {
        return client != null ? client : options.createClient();
    }

    /** 返回后端配置项，供 harness 判定后端类型与工作区根路径。 */
    @Override
    protected SandboxClientOptions clientOptions() {
        return options;
    }

    /** 返回当前快照策略（无参读取版，供 harness 启动逻辑调用）。 */
    @Override
    protected SandboxSnapshotSpec snapshotSpec() {
        return snapshotSpec;
    }

    /** 返回默认工作区规格（无参读取版，供 harness 启动逻辑调用）。 */
    @Override
    protected WorkspaceSpec workspaceSpec() {
        return defaultWorkspaceSpec;
    }

    public SandboxFilesystemSpec setIsolationScope(IsolationScope scope) {
        return super.isolationScope(scope);
    }
}
