package com.hzbank.risk.newsagent.common.platform.constant;

/** ResourceLimits 的默认参数与边界值。 */
public final class ResourceLimits {

    /** 创建业务对象并返回处理结果。 */
    private ResourceLimits() {}

    /** max builder message characters。 */
    public static final int MAX_BUILDER_MESSAGE_CHARACTERS = 20_000;

    /** max markdown characters。 */
    public static final int MAX_MARKDOWN_CHARACTERS = 200_000;

    /** max text resource bytes。 */
    public static final int MAX_TEXT_RESOURCE_BYTES = 1_048_576;

    /** checksum prefix length。 */
    public static final int CHECKSUM_PREFIX_LENGTH = 24;

    /** cache checksum offset。 */
    public static final int CACHE_CHECKSUM_OFFSET = 16;

    /** cache id prefix length。 */
    public static final int CACHE_ID_PREFIX_LENGTH = 8;

    /** storage connect timeout seconds。 */
    public static final int STORAGE_CONNECT_TIMEOUT_SECONDS = 5;

    /** storage read timeout seconds。 */
    public static final int STORAGE_READ_TIMEOUT_SECONDS = 30;

    /** storage call timeout seconds。 */
    public static final int STORAGE_CALL_TIMEOUT_SECONDS = 60;

    /** max builder asset context。 */
    public static final int MAX_BUILDER_ASSET_CONTEXT = 12_000;

    /** max asset preview characters。 */
    public static final int MAX_ASSET_PREVIEW_CHARACTERS = 4_000;

    /** max builder total text。 */
    public static final int MAX_BUILDER_TOTAL_TEXT = 800_000;

    /** max file megabytes。 */
    public static final int MAX_FILE_MEGABYTES = 20;

    /** bytes per kibibyte。 */
    public static final int BYTES_PER_KIBIBYTE = 1024;

    /** max package megabytes。 */
    public static final int MAX_PACKAGE_MEGABYTES = 100;
}
