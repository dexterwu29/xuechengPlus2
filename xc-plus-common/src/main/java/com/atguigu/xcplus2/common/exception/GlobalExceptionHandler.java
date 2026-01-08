package com.atguigu.xcplus2.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理器
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理自定义业务异常
     */
    @ExceptionHandler(MyBusinessException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, Object> handleMyBusinessException(MyBusinessException e) {
        log.error("业务异常：{}", e.getMessage());
        Map<String, Object> errorMap = new HashMap<>();
        if (e.getResultCodeEnum() != null) {
            errorMap.put("code", e.getResultCodeEnum().getCode());
            // 前端优先读取 errMessage，其次读取 message
            errorMap.put("message", e.getMessage());
            errorMap.put("errMessage", e.getMessage());
        } else {
            errorMap.put("code", ResultCodeEnum.UNKNOWN_ERROR.getCode());
            errorMap.put("message", e.getMessage());
            errorMap.put("errMessage", e.getMessage());
        }
        return errorMap;
    }

    /**
     * 处理参数校验异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, Object> handleValidationException(MethodArgumentNotValidException e) {
        BindingResult bindingResult = e.getBindingResult();
        StringBuilder sb = new StringBuilder("参数校验失败：");
        for (FieldError fieldError : bindingResult.getFieldErrors()) {
            sb.append(fieldError.getField()).append(" ").append(fieldError.getDefaultMessage()).append("; ");
        }
        String msg = sb.toString();
        log.error(msg);
        Map<String, Object> errorMap = new HashMap<>();
        errorMap.put("code", ResultCodeEnum.PARAM_VALIDATION_FAILED.getCode());
        errorMap.put("message", msg);
        return errorMap;
    }

    /**
     * 处理其他未知异常
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, Object> handleException(Exception e) {
        log.error("系统异常：", e);
        Map<String, Object> errorMap = new HashMap<>();
        errorMap.put("code", ResultCodeEnum.INTERNAL_SERVER_ERROR.getCode());
        errorMap.put("message", ResultCodeEnum.INTERNAL_SERVER_ERROR.getMessage());
        return errorMap;
    }
}
