package com.hzbank.risk.newsagent.dto.tripartite.docCenter;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 文档中心按 fileId 下载结果：文件名 + 文件字节。 */
@Getter
@AllArgsConstructor
public class DocCenterDownloadResult {

    /** 文件名（含扩展名）。 */
    private final String fileName;

    /** 文件字节内容。 */
    private final byte[] bytes;
}
