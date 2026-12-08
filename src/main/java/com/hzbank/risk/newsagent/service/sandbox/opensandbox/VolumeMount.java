package com.hzbank.risk.newsagent.service.sandbox.opensandbox;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

/**
 * 单个存储卷挂载定义（对齐 OpenSandbox BatchSandbox {@code volumes} 规范）。
 *
 * <p>支持两种存储后端（二选一）：
 * <ul>
 *   <li>内网 K8s BatchSandbox 模式：配置 {@code claimName}（PVC 名称）与可选 {@code subPath}；</li>
 *   <li>本地 Docker 开发模式：配置 {@code hostPath}（宿主机绝对路径）。</li>
 * </ul>
 * 若 {@code name}、{@code mountPath} 或存储后端（{@code claimName}/{@code hostPath}）缺失，
 * 建沙箱前跳过该条目并打印告警日志，不阻断其他合法卷。
 */
@Data
public class VolumeMount {

    /** 卷唯一标识（DNS label，如 task-workspace / workspaces / archives）。 */
    private String name;

    /** 内网 K8s PVC 名称，需先在集群中创建（与 hostPath 二选一）。 */
    private String claimName;

    /** 本地 Docker 绑定挂载的宿主机绝对路径（与 claimName 二选一，仅本地开发环境使用）。 */
    private String hostPath;

    /** 容器内挂载点，绝对路径（如 /workspace 或 /home/app/nas-data/workspaces/{conversationId}）。 */
    private String mountPath;

    /** PVC 内的子路径，用于将同一 PVC 的不同子目录挂载到不同 mountPath（如 workspaces/{taskSubPath}）。 */
    private String subPath;

    /** 是否只读挂载，默认读写。 */
    private boolean readOnly;

    /** 返回当前挂载定义的浅拷贝，避免跨会话复用时互相污染。 */
    @JsonIgnore
    public VolumeMount copy() {
        VolumeMount cloned = new VolumeMount();
        cloned.setName(this.name);
        cloned.setClaimName(this.claimName);
        cloned.setHostPath(this.hostPath);
        cloned.setMountPath(this.mountPath);
        cloned.setSubPath(this.subPath);
        cloned.setReadOnly(this.readOnly);
        return cloned;
    }

    /** 判断当前条目是否具备基本挂载要素（名称、挂载点非空，且 claimName 与 hostPath 恰好配置其一）。 */
    @JsonIgnore
    public boolean hasMountSpec() {
        boolean hasName = name != null && !name.isBlank();
        boolean hasMountPath = mountPath != null && !mountPath.isBlank();
        boolean hasClaim = claimName != null && !claimName.isBlank();
        boolean hasHost = hostPath != null && !hostPath.isBlank();
        return hasName && hasMountPath && (hasClaim ^ hasHost);
    }
}
