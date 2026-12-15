package com.itheima.reggie.common;

/**
 * 业务异常：由 Service 主动抛出，统一交给 {@link GlobalExceptionHandler} 翻译成 Result。
 *
 * <p>默认状态码为 4001（业务失败）；确属必填项为空的场景可显式传 400。</p>
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Integer code;

    public BusinessException(String message) {
        this(ResultCode.BUSINESS_ERROR.getCode(), message);
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }
}
