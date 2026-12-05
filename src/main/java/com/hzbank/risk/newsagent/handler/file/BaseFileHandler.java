package com.hzbank.risk.newsagent.handler.file;

import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * @author yf014
 */
public interface BaseFileHandler {

    /**
     * 获取文件上传处理器编号
     *
     * @return 返回
     */
    String getFileHandlerNo();

    /**
     * 单文件上传
     *
     * @param multipartFile    单文件数据
     * @param uploadHandlerDto 文件参数对象
     * @return 返回
     */
    default ResultObject<?> fileHandling(MultipartFile multipartFile, UploadHandlerDTO uploadHandlerDto) {
        throw new UnsupportedOperationException();
    }

    /**
     * 批量文件上传
     *
     * @param multipartFiles   多文件数据
     * @param uploadHandlerDto 文件参数对象
     * @return 返回
     */
    default ResultObject<?> fileHandling(List<MultipartFile> multipartFiles, UploadHandlerDTO uploadHandlerDto) {
        throw new UnsupportedOperationException();
    }

}
