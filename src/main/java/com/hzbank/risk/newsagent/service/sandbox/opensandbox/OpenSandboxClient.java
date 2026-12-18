package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import java.util.ArrayList;
import java.util.Objects;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hzbank.risk.newsagent.util.IdGenerator;

import io.agentscope.harness.agent.sandbox.Sandbox;
import io.agentscope.harness.agent.sandbox.SandboxClient;
import io.agentscope.harness.agent.sandbox.SandboxException;
import io.agentscope.harness.agent.sandbox.SandboxState;
import io.agentscope.harness.agent.sandbox.WorkspaceSpec;
import io.agentscope.harness.agent.sandbox.json.HarnessSandboxJacksonModule;
import io.agentscope.harness.agent.sandbox.snapshot.RemoteSandboxSnapshot;
import io.agentscope.harness.agent.sandbox.snapshot.RemoteSnapshotSpec;
import io.agentscope.harness.agent.sandbox.snapshot.SandboxSnapshot;
import io.agentscope.harness.agent.sandbox.snapshot.SandboxSnapshotSpec;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * 由 OpenSandbox 支撑的 {@link SandboxClient} 实现。
 *
 * 形态与内置的 Docker 后端保持一致：{@link #create} 生成会话 id，返回一个处于「未启动」状态的
 * {@link OpenSandboxSandbox}；真正的 OpenSandbox 沙箱由 {@link OpenSandboxSandbox#start()} 惰性创建。
 */
@Slf4j
public class OpenSandboxClient implements SandboxClient<OpenSandboxClientOptions> {

    /** 配置项未指定工作区根路径时使用的默认值。 */
    private static final String DEFAULT_WORKSPACE_ROOT = "/workspace";

    /** 运行时配置项引用；用于在 {@link #resume} 时回填 {@code @JsonIgnore} 凭据与生命周期回调。 */
    @Getter(AccessLevel.NONE)
    private final OpenSandboxClientOptions runtimeOptions;

    /** 创建不绑定运行时配置项的客户端（用于独立状态序列化或无回调测试场景）。 */
    public OpenSandboxClient() {
        this(null);
    }

    /** 创建绑定运行时配置项的客户端，确保从持久化快照恢复时能回填运行时凭据与回调。 */
    public OpenSandboxClient(OpenSandboxClientOptions runtimeOptions) {
        this.runtimeOptions = runtimeOptions;
    }

    /**
     * 序列化沙箱状态的 mapper。
     *
     * 无参构造时自行组装已注册 harness 与 OpenSandbox 两个 Jackson 模块的默认实例；
     * 若要往返 {@link SandboxState} 的 JSON，外部注入的 mapper 必须在调用
     * {@link #deserializeState} 之前就已注册 {@link HarnessSandboxJacksonModule} 与
     * {@link OpenSandboxHarnessSandboxJacksonModule}。
     */
    @Getter(AccessLevel.NONE)
    private final ObjectMapper objectMapper =
            new ObjectMapper()
                    .findAndRegisterModules()
                    .registerModule(new HarnessSandboxJacksonModule())
                    .registerModule(new OpenSandboxHarnessSandboxJacksonModule());

    /**
     * 创建沙箱。
     *
     * 此处仅生成状态对象并固化配置，尚未向服务端申请真实资源 —— 真正的沙箱在
     * {@link OpenSandboxSandbox#start()} 时才创建。
     */
    @Override
    public Sandbox create(
            WorkspaceSpec workspaceSpec,
            SandboxSnapshotSpec snapshotSpec,
            OpenSandboxClientOptions options) {
        String sessionId = IdGenerator.sandboxSessionId();

        OpenSandboxState state = new OpenSandboxState();
        state.setSessionId(sessionId);
        state.setWorkspaceSpec(workspaceSpec != null ? workspaceSpec : new WorkspaceSpec());
        OpenSandboxClientOptions effectiveOptions = options != null ? options : runtimeOptions;
        state.setWorkspaceRoot(
                effectiveOptions != null && effectiveOptions.getWorkspaceRoot() != null
                        ? effectiveOptions.getWorkspaceRoot()
                        : DEFAULT_WORKSPACE_ROOT);
        // 由本适配层创建的沙箱，关闭时需要一并销毁。
        state.setSandboxOwned(true);
        // 此时工作区尚未真正建立，待 start() 走完 4 分支启动逻辑后再置位。
        state.setWorkspaceRootReady(false);

        if (effectiveOptions != null) {
            // 快照配置项，供沙箱被回收后重建时重放。
            state.setImage(effectiveOptions.getImage());
            state.setDomain(effectiveOptions.getDomain());
            state.setProtocol(effectiveOptions.getProtocol());
            state.setApiKey(effectiveOptions.getApiKey());
            state.setEnvironment(effectiveOptions.getEnvironment());
            state.setUseServerProxy(effectiveOptions.isUseServerProxy());
            state.setExtensions(effectiveOptions.getExtensions());
            if (effectiveOptions.getVolumes() != null && !effectiveOptions.getVolumes().isEmpty()) {
                state.setVolumes(
                        effectiveOptions.getVolumes().stream()
                                .filter(Objects::nonNull)
                                .map(VolumeMount::copy)
                                .collect(Collectors.toCollection(ArrayList::new)));
            }
            state.setMetadata(effectiveOptions.getMetadata());
            state.setOnSandboxCreated(effectiveOptions.getOnSandboxCreated());
            state.setOnSandboxDestroyed(effectiveOptions.getOnSandboxDestroyed());
            state.setOnSandboxReady(effectiveOptions.getOnSandboxReady());
        }

        if (snapshotSpec != null) {
            state.setSnapshot(snapshotSpec.build(sessionId));
        }

        log.debug(
                "[sandbox-opensandbox] Creating new sandbox: session={}, image={}, domain={}",
                sessionId,
                state.getImage(),
                state.getDomain());
        return new OpenSandboxSandbox(state);
    }

    /**
     * 从既有状态恢复沙箱。
     *
     * <p>这里只还原句柄外壳，并回填因 {@code @JsonIgnore} 未参与序列化的运行时凭据与生命周期回调；
     * 究竟是重连既有沙箱还是新建一个，由 {@link OpenSandboxSandbox#start()} 内部的
     * {@code ensureSandboxRunning()} 决定。
     */
    @Override
    public Sandbox resume(SandboxState state) {
        if (!(state instanceof OpenSandboxState openSandboxState)) {
            throw new IllegalArgumentException(
                    "Expected OpenSandboxState but got: " + state.getClass().getName());
        }
        rebindRuntimeOptions(openSandboxState);
        log.debug(
                "[sandbox-opensandbox] Resuming sandbox: session={}, sandboxId={}",
                openSandboxState.getSessionId(),
                openSandboxState.getSandboxId());
        return new OpenSandboxSandbox(openSandboxState);
    }

    /** 将运行时配置项中的非持久化字段（API Key 与生命周期回调）补注回恢复后的沙箱状态。 */
    private void rebindRuntimeOptions(OpenSandboxState state) {
        if (runtimeOptions == null) {
            return;
        }
        if ((state.getApiKey() == null || state.getApiKey().isBlank())
                && runtimeOptions.getApiKey() != null
                && !runtimeOptions.getApiKey().isBlank()) {
            state.setApiKey(runtimeOptions.getApiKey());
        }
        if (state.getOnSandboxCreated() == null && runtimeOptions.getOnSandboxCreated() != null) {
            state.setOnSandboxCreated(runtimeOptions.getOnSandboxCreated());
        }
        if (state.getOnSandboxDestroyed() == null && runtimeOptions.getOnSandboxDestroyed() != null) {
            state.setOnSandboxDestroyed(runtimeOptions.getOnSandboxDestroyed());
        }
        if (state.getOnSandboxReady() == null && runtimeOptions.getOnSandboxReady() != null) {
            state.setOnSandboxReady(runtimeOptions.getOnSandboxReady());
        }
    }

    /**
     * {@inheritDoc}
     *
     * 空实现：OpenSandbox 沙箱由 {@link OpenSandboxSandbox#shutdown()} 负责释放 ——
     * {@code close()} 会在 {@code stop()} 完成快照持久化之后走到那里。
     */
    @Override
    public void delete(Sandbox sandbox) {
        // 清理动作统一交给 OpenSandboxSandbox.shutdown() 处理。
    }

    /** 将沙箱状态序列化为 JSON；失败时包装成配置异常抛出。 */
    @Override
    public String serializeState(SandboxState state) {
        try {
            return objectMapper.writeValueAsString(state);
        } catch (Exception e) {
            throw new SandboxException.SandboxConfigurationException(
                    "Failed to serialize OpenSandbox sandbox state", e);
        }
    }

    /** 从 JSON 反序列化沙箱状态；失败时包装成配置异常抛出。 */
    @Override
    public SandboxState deserializeState(String json) {
        try {
            return objectMapper.readValue(json, SandboxState.class);
        } catch (Exception e) {
            throw new SandboxException.SandboxConfigurationException(
                    "Failed to deserialize OpenSandbox sandbox state", e);
        }
    }

    /** 反序列化沙箱状态，并把当前运行时的快照客户端重新绑定回状态对象。 */
    @Override
    public SandboxState deserializeState(String json, SandboxSnapshotSpec snapshotSpec) {
        try {
            SandboxState state = objectMapper.readValue(json, SandboxState.class);
            rebindRemoteSnapshot(state, snapshotSpec);
            return state;
        } catch (Exception e) {
            throw new SandboxException.SandboxConfigurationException(
                    "Failed to deserialize OpenSandbox sandbox state", e);
        }
    }

    /**
     * 往返之后重新挂接活跃的快照客户端。
     *
     * <p>{@code RemoteSnapshotSpec} 持有的是不可序列化的客户端，JSON 往返后会丢失，
     * 因此必须从当前运行时重新注入。
     */
    private static void rebindRemoteSnapshot(SandboxState state, SandboxSnapshotSpec snapshotSpec) {
        if (!(snapshotSpec instanceof RemoteSnapshotSpec remoteSnapshotSpec)) {
            return;
        }
        SandboxSnapshot snapshot = state.getSnapshot();
        if (!(snapshot instanceof RemoteSandboxSnapshot)) {
            return;
        }
        // 只沿用原快照 id，客户端换成当前运行时里的这一个。
        state.setSnapshot(
                new RemoteSandboxSnapshot(remoteSnapshotSpec.getClient(), snapshot.getId()));
    }
}
