package com.atguigu.xcplus2.common.result;

import lombok.Data;
import lombok.ToString;


/**
 * 通用响应类
 *
 * @param <T>
 */
@Data
@ToString
public class CommonResponse<T> {

    /**
     * 响应编码,0为正常,-1错误
     */
    private int code;

    /**
     * 响应提示信息
     */
    private String msg;

    /**
     * 响应内容
     */
    private T result;


    public CommonResponse() {
        this(0, "success");
    }

    public CommonResponse(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    /**
     * 错误信息的封装
     *
     * @param msg
     * @param <T>
     * @return
     */
    public static <T> CommonResponse<T> fail(String msg) {
        CommonResponse<T> response = new CommonResponse<T>();
        response.setCode(-1);
        response.setMsg(msg);
        return response;
    }

    public static <T> CommonResponse<T> fail(T result, String msg) {
        CommonResponse<T> response = new CommonResponse<T>();
        response.setCode(-1);
        response.setResult(result);
        response.setMsg(msg);
        return response;
    }

    /**
     * 添加正常响应数据（包含响应内容）
     *
     * @return CommonResponse Rest服务封装相应数据
     */
    public static <T> CommonResponse<T> success(T result) {
        CommonResponse<T> response = new CommonResponse<T>();
        response.setResult(result);
        return response;
    }

    public static <T> CommonResponse<T> success(T result, String msg) {
        CommonResponse<T> response = new CommonResponse<T>();
        response.setResult(result);
        response.setMsg(msg);
        return response;
    }

    /**
     * 添加正常响应数据（不包含响应内容）
     *
     * @return CommonResponse Rest服务封装相应数据
     */
    public static <T> CommonResponse<T> success() {
        return new CommonResponse<T>();
    }

    public Boolean isSuccessful() {
        return this.code == 0;
    }

}