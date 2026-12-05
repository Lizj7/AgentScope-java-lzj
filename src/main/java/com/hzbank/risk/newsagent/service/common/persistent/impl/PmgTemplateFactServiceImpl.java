package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hzbank.risk.newsagent.dto.common.PmgTemplateFactDTO;
import com.hzbank.risk.newsagent.entity.common.PmgTemplateFact;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.common.PmgTemplateFactMapper;
import com.hzbank.risk.newsagent.service.common.persistent.PmgTemplateFactService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "pmgTemplateFactService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PmgTemplateFactServiceImpl implements PmgTemplateFactService {

    private final PmgTemplateFactMapper pmgTemplateFactMapper;

    @Override
    public List<PmgTemplateFactDTO> findByTemplateCode(Long templateCode) {
        List<PmgTemplateFact> entities = pmgTemplateFactMapper.selectList(Wrappers.<PmgTemplateFact>lambdaQuery()
                .eq(PmgTemplateFact::getTemplateCode, templateCode).orderByAsc(PmgTemplateFact::getFactOrder));
        if (CollUtil.isEmpty(entities)) {
            throw new CustomException(SystemErrorCodeEnum.CREATE_SERIAL_NO_ERROR);
        }
        return BeanUtil.copyToList(entities, PmgTemplateFactDTO.class);
    }

}
