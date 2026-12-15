package com.itheima.reggie.common;

import com.itheima.reggie.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;

/**
 * JWT 签发与校验。
 *
 * <p>双密钥：用户端 token 必须由 user-secret 验签且 role=user，
 * 管理端 token 必须由 admin-secret 验签且 role=admin，
 * 因此两端的 token 不能互相冒用。</p>
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private final JwtProperties properties;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
    }

    /** 签发 token */
    public String createToken(Long id, String role, String account) {
        if (id == null || role == null) {
            throw new BusinessException("登录信息不完整，请重新登录");
        }
        LocalDateTime expireAt = LocalDateTime.now().plusSeconds(properties.getExpireSeconds());
        return Jwts.builder()
                .setClaims(Map.of(
                        "id", String.valueOf(id),
                        "role", role,
                        "account", account == null ? "" : account))
                .setIssuedAt(new Date())
                .setExpiration(Date.from(expireAt.atZone(ZoneId.systemDefault()).toInstant()))
                .signWith(keyOf(role), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 校验 token 并返回身份。
     *
     * @param token        纯 token 字符串（不含 Bearer 前缀）
     * @param expectedRole 本次请求要求的角色，user 或 admin
     * @throws BusinessException token 无效、过期或跨端使用
     */
    public LoginIdentity parse(String token, String expectedRole) {
        if (token == null || token.trim().isEmpty()) {
            throw new BusinessException("请先登录");
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(keyOf(expectedRole))
                    .build()
                    .parseClaimsJws(token.trim())
                    .getBody();

            String role = claims.get("role", String.class);
            if (!expectedRole.equals(role)) {
                log.warn("token 跨端使用被拒绝：期望 {}，实际 {}", expectedRole, role);
                throw new BusinessException("登录身份不匹配，请重新登录");
            }

            Object idValue = claims.get("id");
            if (idValue == null) {
                throw new BusinessException("登录信息无效，请重新登录");
            }
            Long id = Long.valueOf(String.valueOf(idValue));
            String account = claims.get("account", String.class);
            return new LoginIdentity(id, role, account);
        } catch (ExpiredJwtException ex) {
            throw new BusinessException("登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException | ClassCastException ex) {
            throw new BusinessException("登录状态无效，请重新登录");
        }
    }

    /** 从 Authorization 请求头提取 token，兼容带或不带 Bearer 前缀 */
    public static String extractToken(String authorization) {
        if (authorization == null || authorization.trim().isEmpty()) {
            return null;
        }
        String value = authorization.trim();
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return value.substring(7).trim();
        }
        return value;
    }

    private javax.crypto.SecretKey keyOf(String role) {
        String secret = LoginIdentity.ROLE_ADMIN.equals(role)
                ? properties.getAdminSecret()
                : properties.getUserSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT 密钥长度不足 32 字节，请检查 reggie.jwt 配置");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
