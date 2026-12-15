package com.itheima.reggie.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 获取登录验证码请求。
 */
@Data
public class SendCodeRequest {

    /** 必填项缺失 → 400；格式不对 → 4001 */
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
