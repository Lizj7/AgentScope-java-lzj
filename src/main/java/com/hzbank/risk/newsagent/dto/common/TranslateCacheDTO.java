package com.hzbank.risk.newsagent.dto.common;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * 翻译值缓存对象
 *
 * @author yf014
 */
@Data
@Builder
public class TranslateCacheDTO {

    /**
     * 缓存单值翻译值
     */
    private Map<String, String> mapValue;

    /**
     * 缓存多值翻译值
     */
    private Map<String, Map<String, String>> multipleMapValue;

}
