package com.hzbank.risk.newsagent.handler.file;

import cn.hutool.core.collection.CollUtil;
import com.hzbank.risk.newsagent.dto.common.BsgSysFileMetaDTO;
import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.service.common.persistent.BsgSysFileMetaService;
import com.hzbank.risk.newsagent.util.ResultObject;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Objects;

/**
 * 直接保存文件，返回文件保存信息
 *
 * @author yf014
 */
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LocalFileHandler implements BaseFileHandler {

    private final BsgSysFileMetaService bsgSysFileMetaService;

    @Override
    public String getFileHandlerNo() {
        return "localFileHandler";
    }

    @Override
    public ResultObject<List<BsgSysFileMetaDTO>> fileHandling(MultipartFile multipartFile, UploadHandlerDTO uploadHandlerDto) {
        BsgSysFileMetaDTO bsgSysFileMetaDto = bsgSysFileMetaService.addUploadFile(multipartFile, uploadHandlerDto);
        if (Objects.isNull(bsgSysFileMetaDto)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
        return ResultObject.success(CollUtil.newArrayList(bsgSysFileMetaDto));
    }

    @Override
    public ResultObject<List<BsgSysFileMetaDTO>> fileHandling(List<MultipartFile> multipartFiles, UploadHandlerDTO uploadHandlerDto) {
        List<BsgSysFileMetaDTO> bsgSysFileMetaDtos = bsgSysFileMetaService.addUploadFile(multipartFiles, uploadHandlerDto);
        if (CollUtil.isEmpty(bsgSysFileMetaDtos)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_UPLOAD_ERROR);
        }
        return ResultObject.success(bsgSysFileMetaDtos);
    }

}
