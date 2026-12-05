package com.hzbank.risk.newsagent.service.common.utils;

import com.hzbank.risk.newsagent.service.common.persistent.SortService;
import com.hzbank.micro.risk.auth.check.dto.outerface.SelectDTO;

import java.util.List;
import java.util.Map;

/**
 * @author yf014
 */
@SuppressWarnings("unused")
public class SortUtils {

    private static SortService sortService;

    private SortUtils() {
    }

    public static void setSortService(SortService sortService) {
        SortUtils.sortService = sortService;
    }

    /**
     * 根据字典编码查询开发七部公共字典项集合
     *
     * @param topSort 字典编码
     * @return 返回
     */
    public static List<SelectDTO> getSelectList(String topSort) {
        return sortService.getSelectList(topSort);
    }

    /**
     * 根据字典编码查询开发七部公共字典项sortNo,sortName的map集合，如果为空则返回空map，特地防止翻译时空指针
     *
     * @param topSort 字典编码
     * @return 返回
     */
    public static Map<String, String> getSelectMap(String topSort) {
        return sortService.getSelectMap(topSort);
    }

    /**
     * 根据字典编码和字典项编码查询开发七部公共字典项
     *
     * @param topSort 字典编码
     * @param sortNo  字典项编码
     * @return 返回
     */
    public static SelectDTO getSelectObject(String topSort, String sortNo) {
        return sortService.getSelectObject(topSort, sortNo);
    }

    /**
     * 根据字典编码和字典项编码查询开发七部公共字典项名称
     *
     * @param topSort 字典编码
     * @param sortNo  字典项编码
     * @return 返回
     */
    public static String getSelectSortName(String topSort, String sortNo) {
        return sortService.getSelectSortName(topSort, sortNo);
    }

    /**
     * 根据单个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param topSort    字典名称
     * @param fatherSort 父级字典名称
     * @return 返回
     */
    public static List<SelectDTO> getSingleCascadeSelect(String topSort, String fatherSort) {
        return sortService.getSingleCascadeSelect(topSort, fatherSort);
    }

    /**
     * 根据多个字典项的字典编码和父级字典项编码查询开发七部公共级联子级字典项
     *
     * @param topSort         字典名称
     * @param fatherSort      父级字典名称
     * @param childrenTopSort 子级字典名称
     * @return 返回
     */
    public static List<SelectDTO> getMultipleCascadeSelect(String topSort, String fatherSort, String childrenTopSort) {
        return sortService.getMultipleCascadeSelect(topSort, fatherSort, childrenTopSort);
    }

}