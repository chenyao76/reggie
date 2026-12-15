package com.itheima.reggie.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置：用户端 / 管理端各一把密钥，避免 token 跨端混用。
 */
@Data
@Component
@ConfigurationProperties(prefix = "reggie.jwt")
public class JwtProperties {

    /** 用户端签名密钥（HS256 至少 32 字节） */
    private String userSecret;

    /** 管理端签名密钥（HS256 至少 32 字节） */
    private String adminSecret;

    /** token 有效期（秒） */
    private long expireSeconds = 43200;
}
