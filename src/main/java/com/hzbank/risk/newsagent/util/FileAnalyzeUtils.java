package com.hzbank.risk.newsagent.util;

import cn.hutool.core.io.IoUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 文件分析接口工具类（multipart/form-data）
 */
@Slf4j
@Component
public class FileAnalyzeUtils {
    
    @Value("${fileType.analyze.url:http://178.187.80.206:8062/diligence_report/file_analyze}")
    private String fileAnalyzeUrlConfig;
    
    private static String fileAnalyzeUrl;
    
    @PostConstruct
    public void init() {
        fileAnalyzeUrl = fileAnalyzeUrlConfig;
    }
    
    /**
     * 调用文件分析接口（使用 File 对象）
     * @param batchNo 批次号
     * @param fileType 文件类型
     * @param file 文件
     * @param custNo 客户编号
     * @param agreementNo 协议号
     * @return 处理响应
     */
    public static String analyze(String batchNo, String fileType, File file, String custNo, String agreementNo) {
        try {
            log.info("调用文件分析接口，url={}, batch_no={}, file_type={}, cust_no={}, agreement_no={}, fileName={}", 
                    fileAnalyzeUrl, batchNo, fileType, custNo, agreementNo, file.getName());
            
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("batch_no", batchNo);
            paramMap.put("file_type", fileType);
            paramMap.put("file", file);
            paramMap.put("cust_no", custNo);
            paramMap.put("agreement_no", agreementNo);
            
            HttpResponse response = HttpUtil.createPost(fileAnalyzeUrl)
                    .form(paramMap)
                    .execute();
            
            String responseBody = response.body();
            log.info("文件分析接口响应：{}", responseBody);
            
            return responseBody;
            
        } catch (Exception e) {
            log.error("调用文件分析接口失败", e);
            return "调用失败：" + e.getMessage();
        }
    }
    
    /**
     * 调用文件分析接口（使用 InputStream，不保存到本地）
     * 注意：调用方负责关闭 inputStream
     * @param batchNo 批次号
     * @param fileType 文件类型
     * @param inputStream 文件输入流
     * @param fileName 文件名
     * @param custNo 客户编号
     * @param agreementNo 协议号
     * @return 处理响应
     */
    public static String analyzeWithStream(String batchNo, String fileType, InputStream inputStream, 
                                          String fileName, String custNo, String agreementNo) {
        try {
            log.info("调用文件分析接口（流模式），url={}, batch_no={}, file_type={}, fileName={}", 
                    fileAnalyzeUrl, batchNo, fileType, fileName);
            
            byte[] fileBytes = IoUtil.readBytes(inputStream);
            
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("batch_no", batchNo);
            paramMap.put("file_type", fileType);
            paramMap.put("cust_no", custNo);
            paramMap.put("agreement_no", agreementNo);
            
            HttpResponse response = HttpUtil.createPost(fileAnalyzeUrl)
                    .form(paramMap)
                    .form("file", fileBytes, fileName)
                    .execute();
            
            String responseBody = response.body();
            log.info("文件分析接口响应：{}", responseBody);
            
            return responseBody;
            
        } catch (Exception e) {
            log.error("调用文件分析接口失败", e);
            return "调用失败：" + e.getMessage();
        }
    }
}
