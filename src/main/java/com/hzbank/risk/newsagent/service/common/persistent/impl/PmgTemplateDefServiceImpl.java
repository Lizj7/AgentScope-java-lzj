package com.hzbank.risk.newsagent.service.common.persistent.impl;

import com.hzbank.risk.newsagent.mapper.common.PmgTemplateDefMapper;
import com.hzbank.risk.newsagent.service.common.persistent.PmgTemplateDefService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @author yf014
 */
@Slf4j
@Service(value = "pmgTemplateDefService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PmgTemplateDefServiceImpl implements PmgTemplateDefService {

    private final PmgTemplateDefMapper pmgTemplateDefMapper;

}
