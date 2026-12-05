package com.hzbank.risk.newsagent.dto.common;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hzbank.risk.newsagent.constant.DateTimeConstant;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * @author yf014
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "文件对象")
public class BsgSysFileMetaDTO {

    @Schema(name = "fileSerialNo", description = "文件编号", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long fileSerialNo;

    @Schema(name = "fileName", description = "文件名称", example = "abc123")
    private String fileName;

    @Schema(name = "originalFileName", description = "原文件名", example = "abc123")
    private String originalFileName;

    @Schema(name = "fileType", description = "文件类型", example = "xml")
    private String fileType;

    @Schema(name = "fileSize", description = "文件大小", example = "1024")
    private Long fileSize;

    @Schema(name = "filePath", description = "存储文件路径", example = "/home/root/")
    private String filePath;

    @Schema(name = "fileStatus", description = "文件状态", example = "1")
    private Integer fileStatus;

    @Schema(name = "batNo", description = "批次号", example = "20200807155126000000015371")
    private String batNo;

    @Schema(name = "contentId", description = "模型内容码", example = "00180001")
    private String contentId;

    @Schema(name = "uploadOper", description = "上传操作员", example = "000080")
    private String uploadOper;

    @Schema(name = "uploadDate", description = "上传日期", example = "2020-02-20 20:20:20")
    @JsonFormat(pattern = DateTimeConstant.DATE_TIME_PATTERN, timezone = DateTimeConstant.TIME_ZONE)
    private Date uploadDate;

    @Schema(name = "deleteOper", description = "删除操作员", example = "000080")
    private String deleteOper;

    @Schema(name = "deleteDate", description = "删除日期", example = "2020-02-20 20:20:20")
    @JsonFormat(pattern = DateTimeConstant.DATE_TIME_PATTERN, timezone = DateTimeConstant.TIME_ZONE)
    private Date deleteDate;

}
