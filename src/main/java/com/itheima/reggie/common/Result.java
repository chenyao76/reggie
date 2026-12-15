package com.itheima.reggie.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 全项目统一响应包装。
 *
 * <p>状态码只有三种，前端只需判断 code：</p>
 * <ul>
 *     <li>{@code 200}：成功</li>
 *     <li>{@code 400}：必填参数为空</li>
 *     <li>{@code 4001}：业务失败（含参数格式错误、账号密码错误、未登录等）</li>
 * </ul>
 *
 * <p>所有 Controller 都返回本对象，异常由 {@link GlobalExceptionHandler} 统一翻译成 Result，
 * 因此接口内部不再各自拼接错误结构。</p>
 *
 * @param <T> data 字段的数据类型
 */
@Data
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 响应状态码：200 / 400 / 4001 */
    private Integer code;

    /** 响应提示信息 */
    private String msg;

    /** 响应数据 */
    private T data;

    public Result() {
    }

    private Result(Integer code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    /** 成功响应，data 为空 */
    public static <T> Result<T> success() {
        return success(null);
    }

    /** 成功响应，默认提示“成功” */
    public static <T> Result<T> success(T data) {
        return success(ResultCode.SUCCESS.getMsg(), data);
    }

    /** 成功响应，自定义提示 */
    public static <T> Result<T> success(String msg, T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), msg, data);
    }

    /** 必填参数为空：400 */
    public static <T> Result<T> paramError(String msg) {
        return new Result<>(ResultCode.PARAM_EMPTY.getCode(), msg, null);
    }

    /** 业务失败：4001 */
    public static <T> Result<T> error(String msg) {
        return error(ResultCode.BUSINESS_ERROR.getCode(), msg);
    }

    /** 指定状态码，仅供异常处理器和少量明确场景使用 */
    public static <T> Result<T> error(Integer code, String msg) {
        return new Result<>(code, msg, null);
    }

    /** 是否成功 */
    public boolean isSuccess() {
        return ResultCode.SUCCESS.getCode().equals(this.code);
    }
}
