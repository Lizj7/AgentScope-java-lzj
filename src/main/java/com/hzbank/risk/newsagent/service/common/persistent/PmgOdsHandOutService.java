package com.hzbank.risk.newsagent.service.common.persistent;

import com.hzbank.risk.newsagent.dto.common.PageDTO;
import com.hzbank.risk.newsagent.dto.common.PageSearchDTO;
import com.hzbank.risk.newsagent.dto.common.PmgOdsHandOutDTO;
import com.hzbank.risk.newsagent.util.ResultObject;

import java.util.List;

/**
 * @author kf0511
 * @date 2023/4/3 20:09
 */
@SuppressWarnings("unused")
public interface PmgOdsHandOutService {

    /**
     * 抽数配置分页查询
     *
     * @param pageSearchDTO 查询条件
     * @return PageDTO<PmgOdsHandOutDTO>
     */
    PageDTO<PmgOdsHandOutDTO> selectPage(PageSearchDTO pageSearchDTO);

    /**
     * 新增抽数配置信息
     *
     * @param pmgOdsHandOutDto pmgOdsHandOutDto
     */
    void insertInfo(PmgOdsHandOutDTO pmgOdsHandOutDto);

    /**
     * 删除配置信息
     *
     * @param id id
     */
    void deleteById(String id);

    /**
     * 抽数
     *
     * @param list list
     * @param type type
     * @return ResultObject
     */
    ResultObject handOut(String type, List<PmgOdsHandOutDTO> list);

    /**
     * 查询抽数配置信息
     *
     * @return List<PmgOdsHandOutDTO>
     */
    List<PmgOdsHandOutDTO> selectList();

    /**
     * 更新配置信息
     *
     * @param pmgOdsHandOutDto pmgOdsHandOutDto
     */
    void update(PmgOdsHandOutDTO pmgOdsHandOutDto);

}
