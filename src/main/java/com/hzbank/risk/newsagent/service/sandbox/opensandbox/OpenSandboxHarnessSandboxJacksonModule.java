package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.jsontype.NamedType;

/**
 * 注册 OpenSandbox 的 {@code NamedType}，使 {@code ObjectMapper} 能够在多态的
 * {@code SandboxState} 基类型上完整往返 {@link OpenSandboxState}。
 *
 * <p>需要与 {@code HarnessSandboxJacksonModule} 配合注册：
 *
 * <pre>{@code
 * ObjectMapper mapper = new ObjectMapper()
 *         .findAndRegisterModules()
 *         .registerModule(new HarnessSandboxJacksonModule())
 *         .registerModule(new OpenSandboxHarnessSandboxJacksonModule());
 * }</pre>
 *
 * <p>任何执行 {@code readValue(json, SandboxState.class)} 的 mapper 都必须注册本模块 ——
 * 缺少它就无法解析 {@code "opensandbox"} 类型判别符。
 *
 * <p>刻意<b>不</b>通过核心类型上的 {@code @JsonSubTypes} 注册：那样会让 {@code agentscope-harness}
 * 反向依赖本模块，形成 Maven 循环依赖。
 */
public class OpenSandboxHarnessSandboxJacksonModule extends SimpleModule {

    /** 写入 {@code SandboxState} JSON 的类型判别符。 */
    public static final String TYPE_NAME = "opensandbox";

    private static final long serialVersionUID = 1L;

    /** 建立 {@link OpenSandboxState} 与类型判别符 {@value #TYPE_NAME} 的映射。 */
    public OpenSandboxHarnessSandboxJacksonModule() {
        super("OpenSandboxHarnessSandboxModule");
        registerSubtypes(new NamedType(OpenSandboxState.class, TYPE_NAME));
    }
}
