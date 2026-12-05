package com.hzbank.risk.newsagent.service.common.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hzbank.risk.newsagent.config.OperBaseInfo;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.common.PmgOdsHandOutDTO;
import com.hzbank.risk.newsagent.dto.common.SearchDTO;
import com.hzbank.risk.newsagent.entity.common.JngOdsHandLog;
import com.hzbank.risk.newsagent.entity.common.PmgOdsHandOut;
import com.hzbank.risk.newsagent.enums.CustomErrorCodeEnum;
import com.hzbank.risk.newsagent.mapper.po.PmgOdsHandOutMapper;
import com.hzbank.risk.newsagent.service.common.JngOdsHandLogService;
import com.hzbank.risk.newsagent.service.common.OdsService;
import com.hzbank.risk.newsagent.service.common.persistent.PmgOdsHandOutService;
import com.hzbank.risk.newsagent.util.QueryWrapperUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import com.hzbank.micro.risk.auth.check.dto.outerface.HandOutBodyDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.OdsOutputDTO;
import com.hzbank.micro.risk.auth.check.dto.outerface.RequestInfoBodyDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @author kf0511
 * @date 2023/4/3 20:09
 */
@Slf4j
@Service("pmgOdsHandOutService")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class PmgOdsHandOutServiceImpl extends ServiceImpl<PmgOdsHandOutMapper, PmgOdsHandOut> implements PmgOdsHandOutService {

    private final OperBaseInfo operBaseInfo;

    private final OdsService odsService;

    private final PmgOdsHandOutMapper pmgOdsHandOutMapper;

    private final JngOdsHandLogService jngOdsHandLogService;

    @Override
    public PageDTO<PmgOdsHandOutDTO> selectPage(PageSearchDTO pageSearchDTO) {
        log.info("操作员:{}产品客户号查询参数{}", operBaseInfo.getOperNo(), JSON.toJSONString(pageSearchDTO));
        SearchDTO<PmgOdsHandOut> searchDto = QueryWrapperUtils.servicePageSearch(pageSearchDTO);
        Page<PmgOdsHandOut> pmgOdsHandOutPage = pmgOdsHandOutMapper.selectPage(searchDto.getPage(), searchDto.getQueryWrapper());
        PageDTO<PmgOdsHandOutDTO> pageDTO = PageDTO.<PmgOdsHandOutDTO>builder().build();
        BeanUtil.copyProperties(pmgOdsHandOutPage, pageDTO, CommonConstant.RECORDS);
        pageDTO.setRecords(BeanUtil.copyToList(pmgOdsHandOutPage.getRecords(), PmgOdsHandOutDTO.class));
        return pageDTO;
    }

    @Override
    public void insertInfo(PmgOdsHandOutDTO pmgOdsHandOutDto) {
        pmgOdsHandOutMapper.insert(BeanUtil.copyProperties(pmgOdsHandOutDto, PmgOdsHandOut.class));
    }

    @Override
    public void deleteById(String id) {
        log.info("删除抽数配置信息id:[{}]", id);
        pmgOdsHandOutMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResultObject<?> handOut(String type, List<PmgOdsHandOutDTO> list) {
        String yesterDay = DateUtil.format(DateUtil.yesterday(), DateTimeConstant.DATE_PATTERN);
        log.info("ods抽数开始,list:[{}],昨天日期:[{}]", list, yesterDay);
        RequestInfoBodyDTO requestDto;
        StringBuilder res = new StringBuilder();
        for (PmgOdsHandOutDTO odsDto : list) {
            requestDto = new RequestInfoBodyDTO();
            requestDto.setDispatcherId(odsDto.getDispatcherId());
            List<JngOdsHandLog> jngList = jngOdsHandLogService.selectList(odsDto.getDispatcherId(), odsDto.getTargetOwner(), odsDto.getTtableName(),
                    odsDto.getSourceOwner(), odsDto.getStableName(), DateUtil.parseDate(yesterDay));
            List<HandOutBodyDTO> odsList = new ArrayList<>();
            if (StrUtil.isBlank(type) && CollUtil.isNotEmpty(jngList)) {
                log.info("该抽数信息已抽取成功，不再继续执行pmgOdsHandOut:{}", odsDto);
            } else {
                if (StrUtil.isBlank(type)) {
                    // 定时任务需要将busiDate改为前一天并更新数据库
                    odsDto.setBusiDate(yesterDay);
                    pmgOdsHandOutMapper.update(BeanUtil.copyProperties(odsDto, PmgOdsHandOut.class), Wrappers.<PmgOdsHandOut>lambdaQuery()
                            .eq(PmgOdsHandOut::getDispatcherId, odsDto.getDispatcherId())
                            .eq(PmgOdsHandOut::getTargetOwner, odsDto.getTargetOwner()).eq(PmgOdsHandOut::getTtableName, odsDto.getTtableName())
                            .eq(PmgOdsHandOut::getSourceOwner, odsDto.getSourceOwner()).eq(PmgOdsHandOut::getStableName, odsDto.getStableName()));
                }
                odsList.add(BeanUtil.copyProperties(odsDto, HandOutBodyDTO.class));
                log.info("需要抽数的数据list:[{}]", odsList);
                requestDto.setList(odsList);
            }
            if (CollUtil.isNotEmpty(odsList)) {
                JngOdsHandLog jngOdsHandLog = BeanUtil.copyProperties(odsList.get(0), JngOdsHandLog.class);
                jngOdsHandLog.setDispatcherId(odsDto.getDispatcherId());
                OdsOutputDTO outputInfo = odsService.handOut(requestDto);
                log.info("抽数返回结果result:[{}]", outputInfo);
                if (!outputInfo.getSuccessed()) {
                    res.append(outputInfo.getExceptionMsg());
                }
                try {
                    jngOdsHandLog.setRegCode(String.valueOf(outputInfo.getExceptionCode()));
                    jngOdsHandLog.setRegMsg(outputInfo.getExceptionMsg());
                    jngOdsHandLog.setRegDate(new Date());
                    jngOdsHandLogService.saveOne(jngOdsHandLog);
                } catch (Exception e) {
                    log.error("保存抽数记录异常", e);
                }
            } else {
                log.info("本次分发id：{}，ods抽数没有要执行的任务", odsDto.getDispatcherId());
            }
        }
        log.info("抽数结束返回信息res:[{}]", res);
        if (StrUtil.isNotBlank(res)) {
            return ResultObject.fail(CustomErrorCodeEnum.ODS_HAND_OUT_ERROR, res);
        }
        return ResultObject.success(res);
    }

    @Override
    public List<PmgOdsHandOutDTO> selectList() {
        List<PmgOdsHandOut> pmgOdsHandOuts = pmgOdsHandOutMapper.selectList(Wrappers.lambdaQuery());
        return BeanUtil.copyToList(pmgOdsHandOuts, PmgOdsHandOutDTO.class);
    }

    @Override
    public void update(PmgOdsHandOutDTO pmgOdsHandOutDto) {
        pmgOdsHandOutMapper.updateById(BeanUtil.copyProperties(pmgOdsHandOutDto, PmgOdsHandOut.class));
    }

}
