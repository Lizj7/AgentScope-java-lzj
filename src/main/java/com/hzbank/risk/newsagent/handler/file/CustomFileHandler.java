package com.hzbank.risk.newsagent.handler.file;

import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.util.ResultObject;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 测试自定义处理器
 *
 * @author yf014
 */
@Component
public class CustomFileHandler implements BaseFileHandler {

    @Override
    public String getFileHandlerNo() {
        return "customFileHandler";
    }

    @Override
    public ResultObject<?> fileHandling(MultipartFile multipartFile, UploadHandlerDTO uploadHandlerDto) {
        return ResultObject.success(uploadHandlerDto.toString());
    }

    @Override
    public ResultObject<?> fileHandling(List<MultipartFile> multipartFiles, UploadHandlerDTO uploadHandlerDto) {
        return ResultObject.success(uploadHandlerDto.toString());
    }

}
