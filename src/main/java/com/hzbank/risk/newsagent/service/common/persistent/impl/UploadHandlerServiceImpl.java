package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import com.hzbank.risk.newsagent.config.FileUploadHandlerProperties;
import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.service.common.persistent.UploadHandlerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;

/**
 * @author yf014
 */
@Slf4j
@Service("uploadHandlerService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class UploadHandlerServiceImpl implements UploadHandlerService, InitializingBean {

    private final FileUploadHandlerProperties fileUploadHandlerProperties;

    private final Map<String, UploadHandlerDTO> uploadHandlerMap = MapUtil.newHashMap();

    @Override
    public UploadHandlerDTO findByHandlerNo(String handlerNo) {
        if (Objects.isNull(uploadHandlerMap.get(handlerNo))) {
            return null;
        }
        return BeanUtil.copyProperties(uploadHandlerMap.get(handlerNo), UploadHandlerDTO.class);
    }

    @Override
    public void afterPropertiesSet() {
        if (CollUtil.isNotEmpty(fileUploadHandlerProperties.getUploadHandler())) {
            fileUploadHandlerProperties.getUploadHandler().forEach(uploadHandlerDto ->
                    uploadHandlerMap.put(uploadHandlerDto.getHandlerNo(), uploadHandlerDto));
        }
    }

}
