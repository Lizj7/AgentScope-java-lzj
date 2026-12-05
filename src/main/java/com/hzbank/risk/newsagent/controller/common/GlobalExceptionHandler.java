package com.hzbank.risk.newsagent.controller.common;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.authority.AuthorityException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeException;
import com.alibaba.csp.sentinel.slots.block.flow.FlowException;
import com.alibaba.csp.sentinel.slots.block.flow.param.ParamFlowException;
import com.alibaba.csp.sentinel.slots.system.SystemBlockException;
import com.hzbank.risk.newsagent.constant.CommonConstant;
import com.hzbank.risk.newsagent.enums.SystemErrorCodeEnum;
import com.hzbank.risk.newsagent.util.CustomException;
import com.hzbank.risk.newsagent.util.ResultObject;
import feign.FeignException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * 统一异常处理
 *
 * @author yf014
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = CustomException.class)
    public ResultObject<?> customExceptionHandler(CustomException e) {
        log.error("捕获到自定义异常", e);
        return ResultObject.fail(e.getErrorCode(), e.getErrorMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = RuntimeException.class)
    public ResultObject<?> runtimeExceptionHandler(RuntimeException e) {
        log.error("捕获到RuntimeException异常", e);
        if (e instanceof FeignException) {
            return ResultObject.fail(
                    SystemErrorCodeEnum.FEIGN_ERROR.getErrorCode(),
                    "外部接口异常：".concat(e.getMessage())
            );
        }
        return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = NullPointerException.class)
    public ResultObject<?> nullPointerExceptionHandler(NullPointerException e) {
        log.error("捕获到NullPointerException异常", e);
        return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, "空指针异常");
    }

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public ResultObject<?> methodArgumentNotValidExceptionHandler(MethodArgumentNotValidException e) {
        log.error("捕获到MethodArgumentNotValidException异常", e);
        String errorMessage = "参数校验失败！";
        BindingResult bindingResult = e.getBindingResult();
        if (bindingResult.hasErrors()) {
            String message = "入参：[{field}]校验失败，原因：[{message}]";
            errorMessage = bindingResult.getFieldErrors().stream().map(error -> {
                if (StrUtil.isBlank(error.getDefaultMessage())) {
                    log.error("入参：[{}]校验失败，原因：[原因未写！] ", error.getField());
                    return message.replace("{field}", error.getField())
                            .replace("{message}", "原因未写！");
                } else {
                    log.error("入参：[{}]校验失败，原因：[{}] ", error.getField(), error.getDefaultMessage());
                    return message.replace("{field}", error.getField())
                            .replace("{message}", error.getDefaultMessage());
                }
            }).collect(Collectors.joining(CommonConstant.LINE_BREAK));
        }
        return ResultObject.fail(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR.getErrorCode(), errorMessage);
    }

    @ResponseBody
    @ExceptionHandler(value = ConstraintViolationException.class)
    public ResultObject<?> constraintViolationExceptionHandler(ConstraintViolationException e) {
        log.error("捕获到ConstraintViolationException异常", e);
        String errorMessage = "参数校验失败！";
        Set<ConstraintViolation<?>> constraintViolations = e.getConstraintViolations();
        if (CollUtil.isNotEmpty(constraintViolations)) {
            String message = "入参：[{field}]校验失败，原因：[{message}]";
            errorMessage = constraintViolations.stream().map(error -> {
                Path path = error.getPropertyPath();
                String field = StreamSupport.stream(path.spliterator(), Boolean.FALSE).map(Path.Node::getName)
                        .collect(Collectors.joining(CommonConstant.VERTICAL));
                if (StrUtil.isBlank(error.getMessage())) {
                    log.error("入参：[{}]校验失败，原因：[原因未写！] ", field);
                    return message.replace("{field}", field).replace("{message}", "原因未写！");
                } else {
                    log.error("入参：[{}]校验失败，原因：[{}] ", field, error.getMessage());
                    return message.replace("{field}", field).replace("{message}", error.getMessage());
                }
            }).collect(Collectors.joining(CommonConstant.LINE_BREAK));
        }
        return ResultObject.fail(SystemErrorCodeEnum.PARAMS_VALIAD_ERROR.getErrorCode(), errorMessage);
    }

    @ResponseBody
    @ExceptionHandler(value = BlockException.class)
    public ResultObject<?> blockExceptionHandler(BlockException e) {
        log.error("断路器异常", e);
        if (e instanceof FlowException) {
            return ResultObject.fail(SystemErrorCodeEnum.SENTINEL_FLOW_ERROR);
        } else if (e instanceof DegradeException) {
            return ResultObject.fail(SystemErrorCodeEnum.SENTINEL_DEGRADE_ERROR);
        } else if (e instanceof ParamFlowException) {
            return ResultObject.fail(SystemErrorCodeEnum.SENTINEL_PARAM_FLOW_ERROR);
        } else if (e instanceof SystemBlockException) {
            return ResultObject.fail(SystemErrorCodeEnum.SENTINEL_SYSTEM_BLOCK_ERROR);
        } else if (e instanceof AuthorityException) {
            return ResultObject.fail(SystemErrorCodeEnum.SENTINEL_AUTHORITY_ERROR);
        } else {
            return ResultObject.fail(SystemErrorCodeEnum.GLOBAL_SYS_ERROR, e.getMessage());
        }
    }

}