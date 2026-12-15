package com.itheima.reggie.common;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;

/**
 * 当前请求身份，由拦截器解析 JWT 后放入 ThreadLocal。
 */
@Data
@AllArgsConstructor
public class LoginIdentity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户端 / 管理端 */
    public static final String ROLE_USER = "user";
    public static final String ROLE_ADMIN = "admin";

    private Long id;
    private String role;
    private String account;

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(role);
    }
}
