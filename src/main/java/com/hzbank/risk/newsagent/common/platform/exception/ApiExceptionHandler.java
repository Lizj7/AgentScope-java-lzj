package com.hzbank.risk.newsagent.common.platform.exception;

import com.hzbank.risk.newsagent.controller.platform.DetailResponse;
import com.hzbank.risk.newsagent.common.platform.constant.ErrorMessages;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 统一将业务、校验和数据库异常转换为中文接口响应。 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** 未匹配的接口或静态资源返回 404，避免被通用处理器误报为系统故障。 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<DetailResponse> handleMissingEndpoint() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new DetailResponse(ErrorMessages.ENDPOINT_NOT_FOUND));
    }

    /** 未预期异常返回统一中文提示，响应和日志均不包含供应商的原始错误内容。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<DetailResponse> handleUnexpectedException(
            Exception exception, HttpServletResponse response) {
        // SSE（text/event-stream）端点 async dispatch 时，Jackson 无法序列化 JSON 到 SSE content-type，
        // 若响应已 committed 则直接跳过，避免 HttpMessageNotWritableException 级联报错。
        if (response.isCommitted() || isSseResponse(response)) {
            LOGGER.error("SSE 请求处理异常（响应已提交或为流式端点），类型：{}", exception.getClass().getSimpleName(), exception);
            return null;
        }
        LOGGER.error("请求处理发生异常，类型：{}", exception.getClass().getSimpleName(), exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new DetailResponse(ErrorMessages.INTERNAL_ERROR + ": " + exception.getMessage()));
    }

    /** 已进入 SSE 输出时不能再写入普通 JSON 响应。 */
    private boolean isSseResponse(HttpServletResponse response) {
        String contentType = response.getContentType();
        return contentType != null && contentType.contains(MediaType.TEXT_EVENT_STREAM_VALUE);
    }
    

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(ApiRequestException.class)
    public ResponseEntity<DetailResponse> handleApiRequestException(ApiRequestException exception) {
        // 流式客户端仅 Accept: text/event-stream，异步启动前的业务错误仍按 HTTP 状态返回 JSON。
        return ResponseEntity.status(exception.getStatus()).contentType(MediaType.APPLICATION_JSON)
                .body(new DetailResponse(exception.getDetail()));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<DetailResponse> handleResourceNotFoundException(
            ResourceNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                .body(new DetailResponse(exception.getMessage()));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<DetailResponse> handleConstraintViolationException(
            ConstraintViolationException exception) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse(exception.getMessage()));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<DetailResponse> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException exception) {
        List<Map<String, Object>> errors =
                exception.getBindingResult().getFieldErrors().stream()
                        .map(
                                error -> {
                                    Map<String, Object> detail = new LinkedHashMap<>();
                                    detail.put("type", error.getCode());
                                    detail.put("loc", List.of("body", error.getField()));
                                    detail.put("msg", error.getDefaultMessage());
                                    return detail;
                                })
                        .toList();
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse(errors));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<DetailResponse> handleHttpMessageNotReadableException() {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new DetailResponse(ErrorMessages.INVALID_REQUEST_BODY));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<DetailResponse> handleUploadTooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(
                        new DetailResponse(
                                ErrorMessages
                                        .UPLOAD_EXCEEDS_THE_120_MB_FILE_OR_128_MB_REQUEST_LIMIT));
    }

    /** 统一处理请求或异常并返回接口结果。 */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<DetailResponse> handleDataAccessException(DataAccessException exception) {
        LOGGER.error(ErrorMessages.DATABASE_OPERATION_FAILED, exception);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new DetailResponse(ErrorMessages.DATABASE_UNAVAILABLE));
    }
}
