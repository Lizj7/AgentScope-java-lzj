package com.hzbank.risk.newsagent.storage;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;
import com.hzbank.risk.newsagent.common.platform.exception.ApiRequestException;
import com.hzbank.risk.newsagent.common.platform.exception.ResourceNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * 基于内存字节数组的 {@link MultipartFile} 通用实现，供本地文件下载与图片识别复用，
 * 消除多处控制器/服务重复手写匿名 MultipartFile 的样板代码。
 */
public final class ByteArrayMultipartFile implements MultipartFile {

    private static final Map<String, MediaType> EXTENSION_MEDIA_TYPES =
            Map.ofEntries(
                    Map.entry("png", MediaType.IMAGE_PNG),
                    Map.entry("jpg", MediaType.IMAGE_JPEG),
                    Map.entry("jpeg", MediaType.IMAGE_JPEG),
                    Map.entry("gif", MediaType.IMAGE_GIF),
                    Map.entry("webp", MediaType.parseMediaType("image/webp")),
                    Map.entry("bmp", MediaType.parseMediaType("image/bmp")),
                    Map.entry("svg", MediaType.parseMediaType("image/svg+xml")),
                    Map.entry("pdf", MediaType.APPLICATION_PDF),
                    Map.entry("txt", MediaType.TEXT_PLAIN),
                    Map.entry("md", MediaType.TEXT_MARKDOWN),
                    Map.entry("json", MediaType.APPLICATION_JSON),
                    Map.entry("html", MediaType.TEXT_HTML),
                    Map.entry("csv", MediaType.parseMediaType("text/csv")));

    private final String name;
    private final String originalFilename;
    private final String contentType;
    private final byte[] content;

    public ByteArrayMultipartFile(
            String name, String originalFilename, String contentType, byte[] content) {
        this.name = name;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.content = content == null ? new byte[0] : content.clone();
    }

    /** 按本地文件路径读取文件并封装为 {@link MultipartFile}。 */
    public static ByteArrayMultipartFile loadFromPath(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            throw new ApiRequestException(
                    HttpStatus.BAD_REQUEST, ErrorMessages.MISSING_OR_EMPTY_REQUIRED_PARAMETER_PATH);
        }
        File file = new File(filePath);
        if (!file.exists() || !file.isFile()) {
            throw new ResourceNotFoundException(ErrorMessages.RESOURCE_NOT_FOUND);
        }
        String fileName = file.getName();
        MediaType mediaType = resolveMediaType(FileUtil.extName(fileName).toLowerCase());
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            return new ByteArrayMultipartFile("file", fileName, mediaType.toString(), bytes);
        } catch (IOException e) {
            throw new ApiRequestException(HttpStatus.INTERNAL_SERVER_ERROR, "读取文件失败: " + e.getMessage());
        }
    }

    /** 根据文件后缀推导 MIME 类型，未知后缀回退为 application/octet-stream。 */
    public static MediaType resolveMediaType(String ext) {
        if (ext == null || ext.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        return EXTENSION_MEDIA_TYPES.getOrDefault(ext.toLowerCase(), MediaType.APPLICATION_OCTET_STREAM);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getOriginalFilename() {
        return originalFilename;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        return content.length == 0;
    }

    @Override
    public long getSize() {
        return content.length;
    }

    @Override
    public byte[] getBytes() {
        return content.clone();
    }

    @Override
    public InputStream getInputStream() {
        return new ByteArrayInputStream(content);
    }

    @Override
    public void transferTo(File dest) throws IOException {
        Files.copy(getInputStream(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
