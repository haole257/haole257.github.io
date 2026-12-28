package com.movie.exception;

import com.movie.common.Result;
import com.movie.enums.ResultCode;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器：所有异常统一返回 {"code": ..., "message": ..., "data": null}
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Object> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Object> handleValidException(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        return Result.error(ResultCode.VALIDATION_ERROR, friendlyValidationMessage(msg));
    }

    @ExceptionHandler(BindException.class)
    public Result<Object> handleBindException(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        return Result.error(ResultCode.VALIDATION_ERROR, friendlyValidationMessage(msg));
    }

    /**
     * 类型转换失败时 Spring 的默认消息含内部类名与原始输入（如
     * "Failed to convert property value of type 'java.lang.String' ..."），
     * 对外统一为友好提示，框架细节仅写入服务端日志。
     */
    private String friendlyValidationMessage(String raw) {
        if (raw != null && (raw.contains("Failed to convert") || raw.contains("java.lang.")
                || raw.contains("For input string"))) {
            log.debug("参数类型转换失败(已脱敏): {}", raw);
            return "请求参数格式错误";
        }
        return raw;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Object> handleConstraintViolation(ConstraintViolationException e) {
        return Result.error(ResultCode.VALIDATION_ERROR, e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public Result<Object> handleBadRequest(Exception e) {
        return Result.error(ResultCode.BAD_REQUEST, "请求参数格式错误");
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public Result<Object> handleNotFound(Exception e) {
        // 未映射路径/静态资源缺失：Spring 6.1 默认抛 NoResourceFoundException，
        // 若被下方 Exception 兜底会误报 500，这里显式归一为 404
        log.debug("资源不存在: {}", e.getMessage());
        return Result.error(ResultCode.NOT_FOUND, "请求的资源不存在");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Object> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return Result.error(ResultCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Object> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一索引冲突: {}", e.getMessage());
        return Result.error(ResultCode.CONFLICT, "数据已存在，请勿重复提交");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Object> handleIllegalArgument(IllegalArgumentException e) {
        return Result.error(ResultCode.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<Object> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.error(ResultCode.SYSTEM_ERROR);
    }
}
