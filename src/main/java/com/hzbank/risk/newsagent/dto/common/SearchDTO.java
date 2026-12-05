package com.hzbank.risk.newsagent.dto.common;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

import java.util.Map;

/**
 * 分页查询对象
 *
 * @author yf014
 */
@Data
public class SearchDTO<T> {

    /**
     * 分页信息
     */
    private Page<T> page;

    /**
     * 查询条件
     */
    private QueryWrapper<T> queryWrapper;

    /**
     * 查询条件
     */
    private Map<String, Object> params;

    public SearchDTO(Page<T> page, Map<String, Object> params) {
        this.page = page;
        this.params = params;
    }

    public SearchDTO(Page<T> page, QueryWrapper<T> queryWrapper) {
        this.page = page;
        this.queryWrapper = queryWrapper;
    }

}
