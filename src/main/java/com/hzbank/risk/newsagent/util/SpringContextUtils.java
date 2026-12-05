package com.hzbank.risk.newsagent.util;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.context.ApplicationContext;

import java.util.Map;

/**
 * Spring 工具类，获取 Spring 上下文 applicationContext
 *
 * @author yf014
 */
@SuppressWarnings("unused")
public class SpringContextUtils {

    private static ApplicationContext applicationContext;

    public static void setApplicationContext(ApplicationContext applicationContext) {
        SpringContextUtils.applicationContext = applicationContext;
    }

    private SpringContextUtils() {
    }

    /**
     * 获取对象
     *
     * @param name bean的名字
     * @return 返回
     * @throws BeansException 报错
     */
    public static Object getBean(String name) throws BeansException {
        return applicationContext.getBean(name);
    }

    /**
     * 获取类型为 clazz 的对象
     *
     * @param clazz 类
     * @return 返回
     * @throws BeansException 报错
     */
    public static <T> T getBean(Class<T> clazz) throws BeansException {
        return applicationContext.getBean(clazz);
    }

    /**
     * 如果给定的 bean 类型在 bean 定义中存在，则返回这些 bean
     *
     * @param clazz 类
     * @return 返回
     * @throws BeansException 报错
     */
    public static <T> Map<String, T> getBeansOfType(Class<T> clazz) throws BeansException {
        return applicationContext.getBeansOfType(clazz);
    }

    /**
     * 如果 BeanFactory 包含一个与所给名称匹配的 bean 定义，则返回 true
     *
     * @param name bean 的名字
     * @return boolean
     */
    public static boolean containsBean(String name) {
        return applicationContext.containsBean(name);
    }

    /**
     * 判断以给定名字注册的 bean 定义是一个 singleton 还是一个 prototype
     * 如果与给定名字相应的 bean 定义没有被找到，将会抛出一个异常（NoSuchBeanDefinitionException）
     *
     * @param name bean的名字
     * @return boolean
     * @throws NoSuchBeanDefinitionException 报错
     */
    public static boolean isSingleton(String name) throws NoSuchBeanDefinitionException {
        return applicationContext.isSingleton(name);
    }

    /**
     * 如果给定的 bean 名字在 bean 定义中存在，返回 bean 的类型
     * 如果与给定名字相应的 bean 定义没有被找到，将会抛出一个异常（NoSuchBeanDefinitionException）
     *
     * @param name bean的名字
     * @return Class 注册对象的类型
     * @throws NoSuchBeanDefinitionException 报错
     */
    public static Class<?> getType(String name) throws NoSuchBeanDefinitionException {
        return applicationContext.getType(name);
    }

    /**
     * 如果给定的 bean 名字在 bean 定义中有别名，则返回这些别名
     * 如果与给定名字相应的 bean 定义没有被找到，将会抛出一个异常（NoSuchBeanDefinitionException）
     *
     * @param name bean 的名字
     * @return 返回
     * @throws NoSuchBeanDefinitionException 报错
     */
    public static String[] getAliases(String name) throws NoSuchBeanDefinitionException {
        return applicationContext.getAliases(name);
    }

}
