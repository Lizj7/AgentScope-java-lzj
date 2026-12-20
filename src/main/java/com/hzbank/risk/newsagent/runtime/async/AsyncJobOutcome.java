package com.hzbank.risk.newsagent.runtime.async;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.lang.Nullable;

/** 精简回执。无摘要或文件时对应字段可为 null，文件引用相对任务工作目录。 */
public record AsyncJobOutcome(@Nullable JsonNode summaryJson, @Nullable String resultFileRef,
        @Nullable String resultSha256) {}
