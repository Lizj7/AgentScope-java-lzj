package com.hzbank.risk.newsagent.service.common.impl;


import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;
import com.hzbank.risk.newsagent.service.common.commService;
import com.hzbank.risk.newsagent.service.common.persistent.SortService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 自定义翻译逻辑处理
 *
 * @author kf0101
 */
@Service("commService")
@Slf4j
public class CommServiceImpl implements commService {

    @Resource
    private SortService sortService;

    @Override
    public SelectDTO getRiskSort(String topSort, String sortNo) {
        if (StringUtils.isBlank(topSort) || StringUtils.isBlank(sortNo)) {
            return null;
        }
        return sortService.getSelectObject(topSort, sortNo);
    }

    @Override
    public String getRiskSortName(String topSort, String sortNo) {
        if (StringUtils.isBlank(topSort) || StringUtils.isBlank(sortNo)) {
            return null;
        }
        SelectDTO selectDto = this.getRiskSort(topSort, sortNo);
        if (selectDto == null) {
            return sortNo;
        }
        String res = selectDto.getSortName();
        if (StringUtils.isBlank(res)) {
            res = sortNo;
        }
        return res;
    }

}
