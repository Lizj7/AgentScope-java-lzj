package com.hzbank.risk.newsagent.factory;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.handler.file.BaseFileHandler;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
public class FileHandlerFactory {

    private static final Map<String, BaseFileHandler> MAP = MapUtil.newHashMap();

    public static BaseFileHandler getFileHandler(String handlerNo) {
        return MAP.get(handlerNo);
    }

    public static void register(String handlerNo, BaseFileHandler baseFileHandler) {
        if (StrUtil.isBlank(handlerNo)) {
            log.error("文件处理器编号为空，无法注册！");
        }
        if (Objects.isNull(baseFileHandler)) {
            log.error("文件处理器编号handlerNo：[{}]的文件处理器为空，无法注册！", handlerNo);
        }
        if (Objects.isNull(MAP.get(handlerNo))) {
            MAP.put(handlerNo, baseFileHandler);
        } else {
            log.error("文件处理器编号handlerNo：[{}]的文件处理器已存在，跳过注册！", handlerNo);
        }
    }

}
