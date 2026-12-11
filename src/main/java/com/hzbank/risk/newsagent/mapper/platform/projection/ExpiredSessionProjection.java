package com.hzbank.risk.newsagent.mapper.platform.projection;

import lombok.Getter;
import lombok.Setter;

/** 租约超时的运行中会话投影，用于故障恢复时批量清理孤儿沙箱容器。 */
@Getter
@Setter
public class ExpiredSessionProjection {

    /** 会话主键。 */
    private String id;

    /** 当前关联的 OpenSandbox 容器实例 ID（可能为空）。 */
    private String sandboxId;
}
