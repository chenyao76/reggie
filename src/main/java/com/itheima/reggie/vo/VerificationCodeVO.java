package com.itheima.reggie.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 发码结果。演示模式下 value 为本次验证码；生产模式为 null。
 */
@Data
@AllArgsConstructor
public class VerificationCodeVO {

    /** 六位验证码（仅演示模式回显） */
    private String value;

    /** 是否为演示模式 */
    private boolean demo;

    /** 验证码有效期（秒） */
    private long expireSeconds;
}
