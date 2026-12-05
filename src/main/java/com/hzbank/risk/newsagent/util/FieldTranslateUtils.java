package com.hzbank.risk.newsagent.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.aop.annotation.TranslateMarkerMeta;
import com.hzbank.risk.newsagent.config.TranslationProperties;
import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.TranslateArgsDTO;
import com.hzbank.risk.newsagent.dto.common.TranslateCacheDTO;
import com.hzbank.risk.newsagent.dto.common.TranslateReturnValueDTO;
import com.hzbank.risk.newsagent.enums.common.TranslateFailedStrategyEnum;
import com.hzbank.risk.newsagent.enums.common.TranslatePolicyEnum;
import com.hzbank.risk.newsagent.factory.FieldTranslateHandlerFactory;
import com.hzbank.risk.newsagent.factory.FieldTypeHandlerFactory;
import com.hzbank.risk.newsagent.handler.field.BaseFieldTypeHandler;
import com.hzbank.risk.newsagent.handler.translate.BaseFieldTranslateHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 字段翻译工具类
 *
 * @author yf014
 * @since 2022-9-20
 */
@Slf4j
@SuppressWarnings({"unused"})
public class FieldTranslateUtils {

    private final static String DEFAULT_TRANSLATE = "defaultTranslate";

    private final static String LABEL_FOR = "labelFor";

    private static TranslationProperties translationProperties;

    public static void setTranslationProperties(TranslationProperties translationProperties) {
        FieldTranslateUtils.translationProperties = translationProperties;
    }

    private FieldTranslateUtils() {
    }

    /**
     * 翻译
     *
     * @param result 翻译对象
     */
    public static void translate(Object result) {
        translate(result, null);
    }

    /**
     * 翻译
     *
     * @param result                  翻译对象
     * @param translateReturnValueDto 翻译参数
     */
    public static void translate(Object result, TranslateReturnValueDTO translateReturnValueDto) {
        // 前置处理被切注解
        translateReturnValueDto = preprocessTranslateReturnValue(translateReturnValueDto);
        // 获取翻译对象实例列表
        List<?> objectList = getTranslateTargetList(result);
        if (CollUtil.isEmpty(objectList)) {
            return;
        }
        // 获取泛型统一的class模型对象的所有字段，转 map 缓存
        Class<?> clazz = objectList.get(0).getClass();
        Field[] fields = clazz.getDeclaredFields();
        if (fields.length == 0) {
            return;
        }
        // 获取所有属性，并且避开安全检查，提升性能
        Map<String, Field> fieldsMap = Stream.of(fields).peek(field -> field.setAccessible(true))
                .collect(Collectors.toMap(Field::getName, f -> f));
        // 获取需要翻译的翻译后属性字段
        Map<Field, Annotation> targetFieldAnnotated = getTargetFields(translateReturnValueDto.getIncludeFields(),
                translateReturnValueDto.getExcludeFields(), fieldsMap);
        if (MapUtil.isEmpty(targetFieldAnnotated)) {
            return;
        }
        // 翻译
        translation(translateReturnValueDto, objectList, targetFieldAnnotated, fieldsMap);
    }

    private static TranslateReturnValueDTO preprocessTranslateReturnValue(TranslateReturnValueDTO translateReturnValueDto) {
        if (Objects.isNull(translateReturnValueDto)) {
            translateReturnValueDto = TranslateReturnValueDTO.builder().policy(TranslatePolicyEnum.ALWAYS_RETRANSLATE)
                    .failedStrategy(TranslateFailedStrategyEnum.NO_REACT).build();
        } else {
            if (Objects.isNull(translateReturnValueDto.getPolicy())) {
                translateReturnValueDto.setPolicy(TranslatePolicyEnum.ALWAYS_RETRANSLATE);
            }
            if (Objects.isNull(translateReturnValueDto.getFailedStrategy())) {
                translateReturnValueDto.setFailedStrategy(TranslateFailedStrategyEnum.NO_REACT);
            }
        }
        return translateReturnValueDto;
    }

    private static List<?> getTranslateTargetList(Object result) {
        List<?> objectList;
        if (Objects.isNull(result)) {
            objectList = CollUtil.newArrayList();
        } else if (result instanceof PageDTO<?> pageDto) {
            if (CollUtil.isEmpty(pageDto.getRecords())) {
                objectList = CollUtil.newArrayList();
            } else {
                objectList = pageDto.getRecords();
            }
        } else if (result instanceof Iterable<?> iterable) {
            objectList = CollUtil.newArrayList(iterable);
        } else {
            objectList = CollUtil.newArrayList(result);
        }
        return objectList;
    }

    private static Map<Field, Annotation> getTargetFields(String[] includeFields, String[] excludeFields,
                                                          Map<String, Field> fieldsMap) {
        Field field;
        Annotation annotation;
        TranslateMarkerMeta translateMarkerMeta;
        Map<Field, Annotation> targetFieldAnnotated = MapUtil.newHashMap();
        if (ArrayUtil.isEmpty(includeFields)) {
            if (ArrayUtil.isNotEmpty(excludeFields)) {
                Stream.of(excludeFields).forEach(fieldsMap::remove);
            }
            if (MapUtil.isEmpty(fieldsMap)) {
                return MapUtil.newHashMap();
            }
            fieldsMap.forEach((key, value) -> put(value, targetFieldAnnotated, Boolean.FALSE));
        } else {
            Set<String> includeFieldSet = CollUtil.newHashSet(includeFields);
            includeFieldSet.removeAll(CollUtil.newHashSet(excludeFields));
            if (CollUtil.isEmpty(includeFieldSet)) {
                return MapUtil.newHashMap();
            }
            includeFieldSet.forEach(includeField -> put(fieldsMap.get(includeField), targetFieldAnnotated, Boolean.TRUE));
        }
        return targetFieldAnnotated;
    }

    private static void put(Field field, Map<Field, Annotation> targetFieldAnnotated, boolean includeFieldFlag) {
        if (Objects.isNull(field)) {
            return;
        }
        if (!AnnotatedElementUtils.hasMetaAnnotationTypes(field, TranslateMarkerMeta.class)) {
            if (translationProperties.isEnableLog()) {
                log.info("翻译字段：[{}]的翻译注解不存在元注解[TranslateMarkerMeta]", field.getName());
            }
            return;
        }
        Annotation annotation = getAnnotation(field);
        if (Objects.isNull(annotation)) {
            return;
        }
        if (includeFieldFlag) {
            // 填写包含属性
            targetFieldAnnotated.put(field, annotation);
        } else {
            // 不填写包含属性，属性需要翻译
            String defaultTranslate = getAnnotationValue(annotation, DEFAULT_TRANSLATE);
            if (StrUtil.isNotBlank(defaultTranslate) && Boolean.parseBoolean(defaultTranslate)) {
                targetFieldAnnotated.put(field, annotation);
            }
        }
    }

    private static String getAnnotationValue(Annotation annotation, String property) {
        try {
            InvocationHandler invocationHandler = Proxy.getInvocationHandler(annotation);
            Method method = annotation.annotationType().getDeclaredMethod(property);
            Object object = invocationHandler.invoke(annotation, method, null);
            if (Objects.nonNull(object)) {
                return object.toString();
            }
        } catch (Throwable e) {
            log.info("获取翻译字段属性值失败！");
        }
        return null;
    }

    private static void translation(TranslateReturnValueDTO translateReturnValueDto, List<?> objectList,
                                    Map<Field, Annotation> targetFieldAnnotated, Map<String, Field> fieldsMap) {
        Annotation annotation;
        Field field, sourceField;
        TranslateArgsDTO translateArgsDto;
        BaseFieldTypeHandler fileTypeHandler;
        String sourceFieldName, sourceFieldValue;
        // 特殊处理字典表等未加本地缓存的翻译，优化批量时的翻译效率
        TranslateCacheDTO translateCacheDto;
        Map<String, TranslateCacheDTO> translateCacheMap = MapUtil.newHashMap();
        for (Map.Entry<Field, Annotation> entry : targetFieldAnnotated.entrySet()) {
            field = entry.getKey();
            annotation = entry.getValue();
            for (Object object : objectList) {
                // 对已经有值的目标字段, 根据翻译策略重新翻译或者跳过不翻译
                if (isIgnoreExist(object, field, translateReturnValueDto.getPolicy())) {
                    continue;
                }
                // 获取翻译码值字段名
                sourceFieldName = getSourceFieldName(field.getName(), getAnnotationValue(annotation, LABEL_FOR));
                if (StrUtil.isEmpty(sourceFieldName)) {
                    continue;
                }
                // 获取翻译码值字段
                sourceField = fieldsMap.get(sourceFieldName);
                if (null == sourceField) {
                    if (translationProperties.isEnableLog()) {
                        log.info("无法找到源字段，sourceFieldName：{}", sourceFieldName);
                    }
                    continue;
                }
                // 获取源字段适配器
                fileTypeHandler = FieldTypeHandlerFactory.getFileTypeHandler(sourceField.getType());
                if (Objects.isNull(fileTypeHandler)) {
                    if (translationProperties.isEnableLog()) {
                        log.info("源字段适配器不存在，sourceFieldName：{}", sourceField.getName());
                    }
                    continue;
                }
                // 如果翻译后 null 不翻译
                try {
                    sourceField.setAccessible(true);
                    sourceFieldValue = fileTypeHandler.dealFieldValueByFieldType(object, sourceField);
                    if (StrUtil.isBlank(sourceFieldValue)) {
                        continue;
                    }
                } catch (Exception e) {
                    log.error("翻译字段适配失败！", e);
                    continue;
                }
                // 生成本地缓存
                translateCacheDto = translateCacheMap.get(sourceFieldName);
                if (Objects.isNull(translateCacheDto)) {
                    translateCacheDto = TranslateCacheDTO.builder().mapValue(MapUtil.newHashMap())
                            .multipleMapValue(MapUtil.newHashMap()).build();
                    translateCacheMap.put(sourceFieldName, translateCacheDto);
                }
                // 组装参数翻译对象
                translateArgsDto = TranslateArgsDTO.builder().field(field).object(object).annotation(annotation)
                        .sourceFieldName(sourceFieldName).sourceFieldValue(sourceFieldValue)
                        .translateCacheDto(translateCacheDto).build();
                // 翻译
                fieldTranslate(translateArgsDto, translateReturnValueDto.getFailedStrategy());
            }
        }
    }

    private static Annotation getAnnotation(Field field) {
        List<Annotation> annotations = Stream.of(field.getDeclaredAnnotations())
                .filter(annotation -> Objects.nonNull(annotation.annotationType().getAnnotation(TranslateMarkerMeta.class)))
                .collect(Collectors.toList());
        Annotation annotation;
        if (CollUtil.isEmpty(annotations)) {
            if (translationProperties.isEnableLog()) {
                log.info("翻译字段：[{}]的翻译注解不存在", field.getName());
            }
            annotation = null;
        } else if (annotations.size() == 1) {
            annotation = annotations.get(0);
        } else {
            if (translationProperties.isEnableLog()) {
                log.info("翻译字段：[{}]的翻译注解存在多个，annotations：{}", field.getName(), annotations);
            }
            annotation = null;
        }
        return annotation;
    }

    private static boolean isIgnoreExist(Object object, Field field, TranslatePolicyEnum policy) {
        boolean flag = false;
        if (TranslatePolicyEnum.isIgnoreExist(policy)) {
            try {
                Object value = field.get(object);
                if (null != value) {
                    if (translationProperties.isEnableLog()) {
                        log.info("目标字段非空, 跳过不翻译");
                    }
                    flag = true;
                }
            } catch (IllegalAccessException e) {
                log.error("获取目标字段值报错, 跳过不翻译", e);
                flag = true;
            }
        }
        return flag;
    }

    private static String getSourceFieldName(String fieldName, String labelFor) {
        String sourceFieldName;
        if (StrUtil.isEmpty(labelFor)) {
            // 如果不填 labelFor 且翻译目标字段为标准默认后缀结尾，去掉标准默认后缀结尾后的字段默认为翻译源
            String suffix = translationProperties.getLabelForAutoTrimSuffix();
            if (fieldName.endsWith(suffix) && fieldName.length() > suffix.length()) {
                sourceFieldName = fieldName.substring(0, fieldName.length() - suffix.length());
            } else {
                if (translationProperties.isEnableLog()) {
                    log.info("未填labelFor且没有以[{}]结尾无法找到源字段，fieldName：{}",
                            translationProperties.getLabelForAutoTrimSuffix(), fieldName);
                }
                sourceFieldName = null;
            }
        } else {
            sourceFieldName = labelFor;
        }
        return sourceFieldName;
    }

    private static void fieldTranslate(TranslateArgsDTO translateArgsDto, TranslateFailedStrategyEnum failedStrategy) {
        BaseFieldTranslateHandler fieldTranslateHandler = FieldTranslateHandlerFactory
                .getFieldTranslateHandler(translateArgsDto.getAnnotation().annotationType());
        Object fieldValue = null;
        try {
            if (Objects.nonNull(fieldTranslateHandler)) {
                fieldValue = fieldTranslateHandler.fieldTranslate(translateArgsDto);
                if (null != fieldValue) {
                    translateArgsDto.getField().set(translateArgsDto.getObject(), fieldValue);
                }
            }
        } catch (Exception e) {
            log.error("翻译失败报错！", e);
        } finally {
            try {
                if (null == fieldValue && TranslateFailedStrategyEnum.isCopySource(failedStrategy)) {
                    translateArgsDto.getField().set(translateArgsDto.getObject(), translateArgsDto.getSourceFieldValue());
                    log.info("翻译失败策略触发，默认设置为源字段值");
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }

}