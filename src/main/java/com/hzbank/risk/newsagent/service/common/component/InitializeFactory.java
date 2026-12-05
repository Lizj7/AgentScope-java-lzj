package com.hzbank.risk.newsagent.service.common.component;

import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.factory.FieldTranslateHandlerFactory;
import com.hzbank.risk.newsagent.factory.FieldTypeHandlerFactory;
import com.hzbank.risk.newsagent.factory.FileHandlerFactory;
import com.hzbank.risk.newsagent.factory.QueryFactory;
import com.hzbank.risk.newsagent.handler.design.BaseQueryHandler;
import com.hzbank.risk.newsagent.handler.field.BaseFieldTypeHandler;
import com.hzbank.risk.newsagent.handler.file.BaseFileHandler;
import com.hzbank.risk.newsagent.handler.translate.BaseFieldTranslateHandler;
import com.hzbank.risk.newsagent.util.SpringContextUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

/**
 * 初始化工厂类
 *
 * @author yf014
 */
@Slf4j
@Component
@DependsOn(value = "assembleUtils")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class InitializeFactory implements InitializingBean {

    @Override
    public void afterPropertiesSet() {
        // 把所有文件上传处理器加载进工厂
        Map<String, BaseFileHandler> fileHandlerMap = SpringContextUtils.getBeansOfType(BaseFileHandler.class);
        fileHandlerMap.entrySet().stream().filter(entry -> StrUtil.isNotBlank(entry.getValue().getFileHandlerNo()))
                .forEach(entry -> FileHandlerFactory.register(entry.getValue().getFileHandlerNo(), entry.getValue()));
        log.info("所有文件上传处理器加载进工厂完成");
        // 把所有源字段适配器加载进工厂
        Map<String, BaseFieldTypeHandler> fieldTypeHandlerMap = SpringContextUtils
                .getBeansOfType(BaseFieldTypeHandler.class);
        fieldTypeHandlerMap.entrySet().stream().filter(entry -> Objects.nonNull(entry.getValue().getFieldType()))
                .forEach(entry -> FieldTypeHandlerFactory.register(entry.getValue().getFieldType(), entry.getValue()));
        log.info("所有源字段适配器加载进工厂完成");
        // 把所有字段翻译处理器加载进工厂
        Map<String, BaseFieldTranslateHandler> fieldTranslateHandlerMap = SpringContextUtils
                .getBeansOfType(BaseFieldTranslateHandler.class);
        fieldTranslateHandlerMap.entrySet().stream()
                .filter(entry -> Objects.nonNull(entry.getValue().getFieldTranslateMarker()))
                .forEach(
                        entry -> FieldTranslateHandlerFactory.register(
                                entry.getValue().getFieldTranslateMarker(),
                                entry.getValue()
                        )
                );
        log.info("所有字段翻译处理器加载进工厂完成");
        // 把所有ES查询条件处理器加载进工厂
        Map<String, BaseQueryHandler> baseQueryHandlerMap = SpringContextUtils.getBeansOfType(BaseQueryHandler.class);
        baseQueryHandlerMap.entrySet().stream().filter(entry -> Objects.nonNull(entry.getValue().getDsl()))
                .forEach(entry -> QueryFactory.register(entry.getValue().getDsl(), entry.getValue()));
        log.info("所有ES查询条件处理器加载进工厂完成");
    }

}
