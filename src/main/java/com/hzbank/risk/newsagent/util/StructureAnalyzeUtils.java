package com.hzbank.risk.newsagent.util;

import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

/**
 * 结构化数据分析接口工具类
 */
@Slf4j
@Component
public class StructureAnalyzeUtils {
    
    @Value("${structure.analyze.url:http://178.187.80.206:8062/diligence_report/structure_analyze}")
    private String structureAnalyzeUrlConfig;
    
    private static String structureAnalyzeUrl;
    
    @PostConstruct
    public void init() {
        structureAnalyzeUrl = structureAnalyzeUrlConfig;
    }
    
    /**
     * 调用结构化数据分析接口
     * @param agreementNo 协议号
     * @param custNo 客户编号
     * @param mainBusiness 主营业务
     * @param industryName 行业名称
     * @return 处理响应
     */
    public static String analyze(String agreementNo, String custNo, String mainBusiness, String industryName) {
        try {
            log.info("调用结构化数据分析接口，url={}, agreement_no={}, cust_no={}", 
                    structureAnalyzeUrl, agreementNo, custNo);
            
            JSONObject requestData = new JSONObject();
            requestData.put("agreement_no", agreementNo);
            requestData.put("cust_no", custNo);
            requestData.put("main_business", mainBusiness);
            requestData.put("industry_name", industryName);
            
            HttpResponse response = HttpUtil.createPost(structureAnalyzeUrl)
                    .header("Content-Type", "application/json")
                    .body(requestData.toJSONString())
                    .execute();
            
            String responseBody = response.body();
            log.info("结构化数据分析接口响应：{}", responseBody);
            
            return responseBody;
            
        } catch (Exception e) {
            log.error("调用结构化数据分析接口失败", e);
            return "调用失败：" + e.getMessage();
        }
    }
}
