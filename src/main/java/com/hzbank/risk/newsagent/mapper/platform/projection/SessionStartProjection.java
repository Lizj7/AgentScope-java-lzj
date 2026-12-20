package com.hzbank.risk.newsagent.mapper.platform.projection;

import java.time.LocalDateTime;

/** 看板会话及其有效首次启动时间，尚未启动时为空。 */
public record SessionStartProjection(String id, LocalDateTime startedAt) {}
