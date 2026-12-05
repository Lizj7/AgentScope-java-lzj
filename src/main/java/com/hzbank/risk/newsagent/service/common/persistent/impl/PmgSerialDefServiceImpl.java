package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hzbank.risk.newsagent.dto.common.PmgTemplateFactDTO;
import com.hzbank.risk.newsagent.entity.common.PmgSerialDef;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.enums.common.TemplateFactTypeEnum;
import com.hzbank.risk.newsagent.mapper.common.PmgSerialDefMapper;
import com.hzbank.risk.newsagent.service.common.persistent.PmgSerialDefService;
import com.hzbank.risk.newsagent.service.common.persistent.PmgTemplateFactService;
import com.hzbank.risk.newsagent.util.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.joda.time.DateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "pmgSerialDefService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PmgSerialDefServiceImpl implements PmgSerialDefService {

    private final PmgSerialDefMapper pmgSerialDefMapper;

    private final PmgTemplateFactService pmgTemplateFactService;

    @Override
    public Long getSerialNo(String sequence) {
        return pmgSerialDefMapper.getSequenceNextVal(sequence);
    }

    @Override
    public String getComplexSerialNo(String sequence, String... factValue) {
        List<PmgTemplateFactDTO> pmgTemplateFactDtos = pmgTemplateFactService.findByTemplateCode(getTemplateCodeBySequence(sequence));
        // 模板要素填充自定义字符串值
        int index = 0;
        for (PmgTemplateFactDTO dto : pmgTemplateFactDtos) {
            if (StrUtil.isBlank(dto.getFactValue()) && index < factValue.length) {
                dto.setFactValue(factValue[index]);
                index++;
            }
            if (index == factValue.length) {
                break;
            }
        }
        // 生成序列号
        return pmgTemplateFactDtos.stream().map(dto -> getTemplateFactMask(dto, sequence)).collect(Collectors.joining());
    }

    private Long getTemplateCodeBySequence(String sequence) {
        PmgSerialDef entity = pmgSerialDefMapper.selectOne(Wrappers.<PmgSerialDef>lambdaQuery()
                .select(PmgSerialDef::getTemplateCode).eq(PmgSerialDef::getSequence, sequence));
        if (Objects.isNull(entity) || Objects.isNull(entity.getTemplateCode())) {
            throw new CustomException(SystemErrorCodeEnum.CREATE_SERIAL_NO_ERROR);
        }
        return entity.getTemplateCode();
    }

    private String getTemplateFactMask(PmgTemplateFactDTO pmgTemplateFactDto, String sequence) {
        TemplateFactTypeEnum templateFactTypeEnum = TemplateFactTypeEnum.getByFactType(pmgTemplateFactDto.getFactType());
        if (Objects.isNull(templateFactTypeEnum)) {
            throw new CustomException(SystemErrorCodeEnum.CREATE_SERIAL_NO_ERROR);
        }
        String factMask;
        switch (templateFactTypeEnum) {
            case FACTOR_TYPE_DATE:
                factMask = DateTime.now().toString(pmgTemplateFactDto.getFactValue());
                break;
            case FACTOR_TYPE_FIXED_STRING:
            case FACTOR_TYPE_CUSTOM_STRING:
                factMask = pmgTemplateFactDto.getFactValue();
                break;
            case FACTOR_TYPE_SERIAL:
                factMask = pmgSerialDefMapper.getLpadSequenceNextVal(sequence, Integer.parseInt(pmgTemplateFactDto.getFactValue()));
                break;
            default:
                throw new CustomException(SystemErrorCodeEnum.CREATE_SERIAL_NO_ERROR);
        }
        return factMask;
    }

}
