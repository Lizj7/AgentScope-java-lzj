package com.hzbank.risk.newsagent.dto.common;

import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 文件生成参数对象
 *
 * @author yf014
 */
@Data
@Builder
public class DownLoadDTO {

    /**
     * httpServletResponse
     */
    private HttpServletResponse httpServletResponse;

    /**
     * 文件名称
     */
    private String fileName;

    /**
     * 表头字段
     */
    private List<String> heads;

    /**
     * 表头中文名称
     */
    private List<String> headsCn;

    /**
     * 反射对象类型
     */
    private Class<?> clazz;

    /**
     * 方式一：数据对象集合
     */
    private List<?> dataObjectList;

    /**
     * 方式二：数据 Map 集合
     */
    private List<Map<String, Object>> dataMapList;

    /**
     * 方式三：数据数组集合
     */
    private List<Object[]> dataArrayList;

    /**
     * 分页生成数据--ExcelWriter
     */
    private ExcelWriter excelWriter;

    /**
     * 分页生成数据--WriteSheet
     */
    private WriteSheet writeSheet;

}
