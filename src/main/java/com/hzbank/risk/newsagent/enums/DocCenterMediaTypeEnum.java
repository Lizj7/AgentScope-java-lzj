package com.hzbank.risk.newsagent.enums;

import lombok.Getter;

/** 文档中台预览支持的文件类型（扩展名 → 文档中台 type 参数）。 */
@Getter
public enum DocCenterMediaTypeEnum {

    PDF("pdf", "f"),
    MD("md", "x"),
    XLSX("xlsx", "s");

    /** 文件扩展名（小写）。 */
    private final String ext;
    /** 文档中台 open 接口的 type 参数值。 */
    private final String mediaType;

    DocCenterMediaTypeEnum(String ext, String mediaType) {
        this.ext = ext;
        this.mediaType = mediaType;
    }

    public static boolean isSupported(String ext) {
        return fromExt(ext) != null;
    }

    /** 按扩展名查枚举，不支持返回 null。 */
    public static DocCenterMediaTypeEnum fromExt(String ext) {
        if (ext == null) {
            return null;
        }
        for (DocCenterMediaTypeEnum e : values()) {
            if (e.ext.equals(ext)) {
                return e;
            }
        }
        return null;
    }
}
