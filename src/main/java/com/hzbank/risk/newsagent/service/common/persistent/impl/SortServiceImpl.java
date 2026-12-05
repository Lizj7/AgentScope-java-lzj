package com.hzbank.risk.newsagent.service.common.persistent.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.client.feign.common.SortFeignService;
import com.hzbank.risk.newsagent.service.common.persistent.SortService;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Service("sortService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class SortServiceImpl implements SortService {

    private final SortFeignService sortFeignService;

    @Value(value = "${app-name}")
    private String appName;

    private <T> T getResult(ResultObject<T> resultObject) {
        if (resultObject.isFail()) {
            return null;
        }
        return resultObject.getResult();
    }

    @Override
    public List<SelectDTO> getSelectList(String topSort) {
        if (StrUtil.isBlank(topSort)) {
            return CollUtil.newArrayList();
        }
        List<SelectDTO> selectDtos = getResult(sortFeignService.findSelectListByCacheName(appName, topSort));
        return CollUtil.isEmpty(selectDtos) ? CollUtil.newArrayList() : selectDtos;
    }

    @Override
    public Map<String, String> getSelectMap(String topSort) {
        if (StrUtil.isBlank(topSort)) {
            return MapUtil.newHashMap();
        }
        List<SelectDTO> selectDtos = getResult(sortFeignService.findSelectListByCacheName(appName, topSort));
        if (CollUtil.isEmpty(selectDtos)) {
            return MapUtil.newHashMap();
        }
        return selectDtos.stream().collect(Collectors.toMap(SelectDTO::getSortNo, SelectDTO::getSortName));
    }

    @Override
    public SelectDTO getSelectObject(String topSort, String sortNo) {
        if (StrUtil.isBlank(topSort) || StrUtil.isBlank(sortNo)) {
            return null;
        }
        SelectDTO selectDto = getResult(sortFeignService.findSelectByCacheName(appName, topSort, sortNo));
        if (Objects.nonNull(selectDto) && StrUtil.isBlank(selectDto.getTopSort()) && StrUtil.isBlank(selectDto.getSortNo())) {
            return null;
        }
        return selectDto;
    }

    @Override
    public String getSelectSortName(String topSort, String sortNo) {
        if (StrUtil.isBlank(topSort) || StrUtil.isBlank(sortNo)) {
            return null;
        }
        SelectDTO selectDto = getResult(sortFeignService.findSelectByCacheName(appName, topSort, sortNo));
        if (Objects.isNull(selectDto) || StrUtil.isBlank(selectDto.getSortName())) {
            return null;
        }
        return selectDto.getSortName();
    }

    @Override
    public List<SelectDTO> getSingleCascadeSelect(String topSort, String fatherSort) {
        if (StrUtil.isBlank(topSort)) {
            return CollUtil.newArrayList();
        }
        List<SelectDTO> selectDtos = getResult(sortFeignService.getSingleCascadeSelect(appName, topSort, fatherSort));
        return CollUtil.isEmpty(selectDtos) ? CollUtil.newArrayList() : selectDtos;
    }

    @Override
    public List<SelectDTO> getMultipleCascadeSelect(String topSort, String fatherSort, String childrenTopSort) {
        if (StrUtil.isBlank(topSort)) {
            return CollUtil.newArrayList();
        }
        List<SelectDTO> selectDtos = getResult(sortFeignService.getMultipleCascadeSelect(appName, topSort, fatherSort,
                childrenTopSort));
        return CollUtil.isEmpty(selectDtos) ? CollUtil.newArrayList() : selectDtos;
    }

}
