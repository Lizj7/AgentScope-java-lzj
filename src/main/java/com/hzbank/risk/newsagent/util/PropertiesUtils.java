package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Slf4j
@SuppressWarnings("unused")
public class PropertiesUtils {

    private PropertiesUtils() {
    }

    private static ApplicationContext applicationContext;

    public static void setApplicationContext(ApplicationContext applicationContext) {
        PropertiesUtils.applicationContext = applicationContext;
    }

    public static String getProperty(String key) {
        return applicationContext.getEnvironment().getProperty(key);
    }

    public static <T> T getProperty(String key, Class<T> clazz) {
        return applicationContext.getEnvironment().getProperty(key, clazz);
    }

    public static <T> List<T> getCollectionProperties(String key, Class<T> clazz) {
        List<?> properties = applicationContext.getEnvironment().getProperty(key, List.class);
        if (Objects.isNull(properties)) {
            return CollUtil.newArrayList();
        }
        return properties.stream().map(clazz::cast).collect(Collectors.toList());
    }

}
