package com.atguigu.xcplus2.common.exception;

/**
 * 自定义业务异常
 */
public class MyBusinessException extends RuntimeException {

    private ResultCodeEnum resultCodeEnum;

    public MyBusinessException(ResultCodeEnum resultCodeEnum) {
        super(resultCodeEnum.getMessage());
        this.resultCodeEnum = resultCodeEnum;
    }

    public MyBusinessException(ResultCodeEnum resultCodeEnum, String message) {
        super(message);
        this.resultCodeEnum = resultCodeEnum;
    }

    public MyBusinessException(String message) {
        super(message);
    }

    public ResultCodeEnum getResultCodeEnum() {
        return resultCodeEnum;
    }
}
