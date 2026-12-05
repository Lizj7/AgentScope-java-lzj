package com.hzbank.risk.newsagent.controller.common;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.ecm.client.bm.entity.BmEcmObject;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.dto.common.BsgSysFileMetaDTO;
import com.hzbank.risk.newsagent.dto.common.UploadHandlerDTO;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.enums.common.ContentIdEnum;
import com.hzbank.risk.newsagent.factory.FileHandlerFactory;
import com.hzbank.risk.newsagent.service.common.persistent.BsgSysFileMetaService;
import com.hzbank.risk.newsagent.service.common.persistent.UploadHandlerService;
import com.hzbank.risk.newsagent.util.EcmUtils;
import com.hzbank.risk.newsagent.util.ResultObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tools.zip.ZipEntry;
import org.apache.tools.zip.ZipOutputStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author yf014
 */
@Tag(name = "文件处理相关", description = "FileController")
@Slf4j
@RestController
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class FileController {

    private final static int UPLOAD_FILENAME_MAX_LEAGTH = 50;

    private final UploadHandlerService uploadHandlerService;

    private final BsgSysFileMetaService bsgSysFileMetaService;

    private final static String HANDLER_NO = "handlerNo";

    private final static String COMMON = "common";

    private final static String CONTENT_ID = "contentId";

    @Operation(summary = "文件上传，支持一次请求处理多个文件", hidden = true)
    @PostMapping(value = "/file/uploadFile")
    public ResultObject<?> handleFileUpload(@RequestParam("multipartFiles") List<MultipartFile> multipartFiles,
                                            @RequestParam Map<String, Object> params) {
        if (CollUtil.isEmpty(multipartFiles)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL);
        }
        if (Objects.isNull(params.get(HANDLER_NO))) {
            return ResultObject.fail(SystemErrorCodeEnum.CUSTOM_HANDLENO_NON_EXISTENT);
        }
        UploadHandlerDTO uploadHandlerDto = uploadHandlerService.findByHandlerNo(params.get(HANDLER_NO).toString());
        if (Objects.isNull(uploadHandlerDto)) {
            return ResultObject.fail(SystemErrorCodeEnum.CUSTOM_HANDLENO_NOT_FOUND);
        }
        uploadHandlerDto.setParams(params);
        ContentIdEnum contentIdEnum;
        if (StrUtil.equals(COMMON, uploadHandlerDto.getModule())) {
            contentIdEnum = ContentIdEnum.getByContentId(params.get(CONTENT_ID).toString());
        } else {
            contentIdEnum = ContentIdEnum.getByModule(uploadHandlerDto.getModule());
        }
        if (Objects.isNull(contentIdEnum)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_CONTENT_ID_ERROR);
        }
        uploadHandlerDto.setContentIdEnum(contentIdEnum);
        for (MultipartFile multipartFile : multipartFiles) {
            if (Objects.requireNonNull(multipartFile.getOriginalFilename()).length() > UPLOAD_FILENAME_MAX_LEAGTH) {
                return ResultObject.fail(SystemErrorCodeEnum.FILE_NAME_EXCEED_MAX_LENGTH,
                        multipartFile.getOriginalFilename(), multipartFile.getOriginalFilename().length(),
                        UPLOAD_FILENAME_MAX_LEAGTH);
            }
            if (multipartFile.getSize() > uploadHandlerDto.getMaxUploadSize()) {
                return ResultObject.fail(SystemErrorCodeEnum.FILE_SIZE_EXCEED_MAX_LENGTH,
                        multipartFile.getOriginalFilename(), multipartFile.getSize(),
                        uploadHandlerDto.getMaxUploadSize());
            }
        }
        // 处理上传文件
        if (multipartFiles.size() == 1) {
            return FileHandlerFactory.getFileHandler(uploadHandlerDto.getHandlerNo())
                    .fileHandling(multipartFiles.get(0), uploadHandlerDto);
        } else {
            // 如果想执行多文件上传方法，注意上传文件只有一份时会出现异常
            return FileHandlerFactory.getFileHandler(uploadHandlerDto.getHandlerNo())
                    .fileHandling(multipartFiles, uploadHandlerDto);
        }
    }

    @Operation(summary = "直接访问单个文件")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/directAccessFile")
    public ResultObject<?> directAccessFile(@RequestParam(value = "fileSerialNo") Long fileSerialNo) {
        BsgSysFileMetaDTO bsgSysFileMetaDto = bsgSysFileMetaService.selectById(fileSerialNo);
        if (Objects.isNull(bsgSysFileMetaDto)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL);
        }
        String url = EcmUtils.directAccess(bsgSysFileMetaDto.getBatNo(), bsgSysFileMetaDto.getContentId());
        return StrUtil.isBlank(url) ? ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL) : ResultObject.success(url);
    }

    @Operation(summary = "下载单个文件")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/downloadFile")
    public void downloadFile(HttpServletResponse httpServletResponse, @RequestParam(value = "fileSerialNo") Long fileSerialNo) {
        BsgSysFileMetaDTO bsgSysFileMetaDto = bsgSysFileMetaService.selectById(fileSerialNo);
        if (Objects.isNull(bsgSysFileMetaDto)) {
            return;
        }
        BmEcmObject bmEcmObject = EcmUtils.download(bsgSysFileMetaDto.getBatNo(), bsgSysFileMetaDto.getContentId());
        if (Objects.isNull(bmEcmObject)) {
            return;
        }
        OutputStream os = null;
        try {
            String fileName = bsgSysFileMetaDto.getOriginalFileName();
            if (StrUtil.isNotBlank(bsgSysFileMetaDto.getFileType())) {
                fileName = fileName.concat(CommonConstant.POINT).concat(bsgSysFileMetaDto.getFileType());
            }
            httpServletResponse.setContentType("multipart/octet-stream;charset=UTF-8");
            httpServletResponse.setHeader(
                    "Content-Disposition",
                    "attachment;filename=".concat(URLEncoder.encode(fileName, StandardCharsets.UTF_8))
            );
            os = httpServletResponse.getOutputStream();
            int bytesRead;
            byte[] bytes = new byte[1024];
            while ((bytesRead = bmEcmObject.getInputStream().read(bytes)) > 0) {
                os.write(bytes, 0, bytesRead);
            }
            bmEcmObject.getInputStream().close();
            os.flush();
            os.close();
        } catch (IOException e) {
            log.error("下载文件处理异常！", e);
        } finally {
            try {
                if (Objects.nonNull(os)) {
                    os.close();
                }
            } catch (IOException e) {
                log.error("输出流关闭失败", e);
            }
        }
    }

    @Operation(summary = "直接访问多个文件")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/directAccessFiles")
    public ResultObject<?> directAccessFiles(@RequestParam(value = "fileSerialNos") List<Long> fileSerialNos) {
        List<BsgSysFileMetaDTO> bsgSysFileMetaDtos = bsgSysFileMetaService.selectBatchIds(fileSerialNos);
        if (CollUtil.isEmpty(bsgSysFileMetaDtos)) {
            return ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL);
        }
        List<String> urls = bsgSysFileMetaDtos.stream()
                .map(dto -> EcmUtils.directAccess(dto.getBatNo(), dto.getContentId())).filter(StrUtil::isNotBlank)
                .collect(Collectors.toList());
        return CollUtil.isEmpty(urls) ? ResultObject.fail(SystemErrorCodeEnum.FILE_IS_NULL) : ResultObject.success(urls);
    }

    @Operation(summary = "大文件多文件压缩下载处理")
    @Parameter(name = "fileSerialNos", description = "文件编号集合", required = true)
    @GetMapping(value = "/file/downloadFiles")
    public void downloadFiles(HttpServletResponse httpServletResponse,
                              @RequestParam(value = "fileSerialNos") List<Long> fileSerialNos) {
        List<BsgSysFileMetaDTO> bsgSysFileMetaDtos = bsgSysFileMetaService.selectBatchIds(fileSerialNos);
        if (CollUtil.isEmpty(bsgSysFileMetaDtos)) {
            return;
        }
        int bytesRead;
        String fileName;
        BmEcmObject bmEcmObject = null;
        ZipOutputStream zos = null;
        byte[] bytes = new byte[1024];
        httpServletResponse.setCharacterEncoding("UTF-8");
        httpServletResponse.setContentType("multipart/octet-stream");
        try {
            httpServletResponse.setHeader(
                    "Content-Disposition",
                    "attachment;fileName=".concat(URLEncoder.encode("全部文件.zip", StandardCharsets.UTF_8))
            );
            zos = new ZipOutputStream(httpServletResponse.getOutputStream());
            zos.setEncoding("GBK");
            for (BsgSysFileMetaDTO bsgSysFileMetaDto : bsgSysFileMetaDtos) {
                bmEcmObject = EcmUtils.download(bsgSysFileMetaDto.getBatNo(), bsgSysFileMetaDto.getContentId());
                if (Objects.isNull(bmEcmObject)) {
                    continue;
                }
                fileName = bsgSysFileMetaDto.getOriginalFileName();
                if (StrUtil.isNotBlank(bsgSysFileMetaDto.getFileType())) {
                    fileName = fileName.concat(CommonConstant.POINT).concat(bsgSysFileMetaDto.getFileType());
                }
                zos.putNextEntry(new ZipEntry(fileName));
                while ((bytesRead = bmEcmObject.getInputStream().read(bytes)) > 0) {
                    zos.write(bytes, 0, bytesRead);
                }
                bmEcmObject.getInputStream().close();
            }
            zos.flush();
            zos.close();
        } catch (IOException e) {
            log.error("压缩下载文件处理异常！", e);
        } finally {
            try {
                if (Objects.nonNull(bmEcmObject) && Objects.nonNull(bmEcmObject.getInputStream())) {
                    bmEcmObject.getInputStream().close();
                }
                if (Objects.nonNull(zos)) {
                    zos.close();
                }
            } catch (IOException e) {
                log.error("输出流关闭失败", e);
            }
        }
    }

    @Operation(summary = "查询单个文件信息")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/selectById")
    public ResultObject<?> selectById(@RequestParam(value = "fileSerialNo") Long fileSerialNo) {
        return ResultObject.success(bsgSysFileMetaService.selectById(fileSerialNo));
    }

    @Operation(summary = "批量查询文件信息")
    @Parameter(name = "fileSerialNos", description = "文件编号list集合", required = true)
    @GetMapping(value = "/file/selectBatchIds")
    public ResultObject<?> selectBatchIds(@RequestParam(value = "fileSerialNos") List<Long> fileSerialNos) {
        return ResultObject.success(bsgSysFileMetaService.selectBatchIds(fileSerialNos));
    }

    @Operation(summary = "软删除单个文件")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/softDeleteById")
    public ResultObject<?> softDeleteById(@RequestParam(value = "fileSerialNo") Long fileSerialNo) {
        bsgSysFileMetaService.softDeleteById(fileSerialNo);
        return ResultObject.success();
    }

    @Operation(summary = "软批量删除文件")
    @Parameter(name = "fileSerialNos", description = "文件编号list集合", required = true)
    @GetMapping(value = "/file/softDeleteBatchIds")
    public ResultObject<?> softDeleteBatchIds(@RequestParam(value = "fileSerialNos") List<Long> fileSerialNos) {
        bsgSysFileMetaService.softDeleteBatchIds(fileSerialNos);
        return ResultObject.success();
    }

    @Operation(summary = "删除单个文件")
    @Parameter(name = "fileSerialNo", description = "文件编号", required = true)
    @GetMapping(value = "/file/deleteById")
    public ResultObject<?> deleteById(@RequestParam(value = "fileSerialNo") Long fileSerialNo) {
        bsgSysFileMetaService.deleteById(fileSerialNo);
        return ResultObject.success();
    }

    @Operation(summary = "批量删除文件")
    @Parameter(name = "fileSerialNos", description = "文件编号list集合", required = true)
    @GetMapping(value = "/file/deleteBatchIds")
    public ResultObject<?> deleteBatchIds(@RequestParam(value = "fileSerialNos") List<Long> fileSerialNos) {
        bsgSysFileMetaService.deleteBatchIds(fileSerialNos);
        return ResultObject.success();
    }

}