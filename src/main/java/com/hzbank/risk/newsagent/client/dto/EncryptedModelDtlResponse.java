package com.hzbank.risk.newsagent.client.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class EncryptedModelDtlResponse implements Serializable {
    private String file;
    private String fileId;
    private String fileNo;
    private String contentId;
    private String fileName;
    private String fileSize;
    private String format;
    private Integer version;
    private String operTime;
}
