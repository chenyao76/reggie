package com.itheima.reggie.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itheima.reggie.common.BusinessException;
import com.itheima.reggie.common.JwtTokenProvider;
import com.itheima.reggie.common.LoginContext;
import com.itheima.reggie.common.LoginIdentity;
import com.itheima.reggie.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 认证拦截器：按请求路径选择用户端 / 管理端密钥解析 JWT，并把身份写入 ThreadLocal。
 *
 * <p>未登录或 token 无效时直接返回统一 Result（code = 4001），不再写 Session。</p>
 */
@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** 无需登录的路径：静态页面、登录接口、发码接口、错误页 */
    private static final String[] WHITE_LIST = {
            "/backend/**",
            "/front/**",
            "/error",
            "/favicon.ico",
            "/webjars/**",
            "/user/auth/sendCode",
            "/user/auth/login",
            "/user/sendMsg",
            "/user/login",
            "/admin/auth/login",
            "/employee/login"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(JwtTokenProvider jwtTokenProvider, ObjectMapper objectMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String uri = request.getRequestURI();

        // 浏览器预检请求直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        if (isWhite(uri)) {
            return true;
        }

        String role = requiredRole(uri);
        if (role == null) {
            return true;
        }

        try {
            String token = JwtTokenProvider.extractToken(request.getHeader("Authorization"));
            LoginIdentity identity = jwtTokenProvider.parse(token, role);
            LoginContext.set(identity);
            return true;
        } catch (BusinessException ex) {
            LoginContext.clear();
            log.info("请求 {} 未通过认证：{}", uri, ex.getMessage());
            writeResult(response, Result.error(ex.getCode(), ex.getMessage()));
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 无论成功失败都清理 ThreadLocal，防止线程复用串号
        LoginContext.clear();
    }

    /** /user/** 走用户端密钥，/admin/** 和旧版 /employee/** 走管理端密钥 */
    private String requiredRole(String uri) {
        if (uri.startsWith("/user/")) {
            return LoginIdentity.ROLE_USER;
        }
        if (uri.startsWith("/admin/") || uri.startsWith("/employee/")) {
            return LoginIdentity.ROLE_ADMIN;
        }
        return null;
    }

    private boolean isWhite(String uri) {
        for (String pattern : WHITE_LIST) {
            if (MATCHER.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private void writeResult(HttpServletResponse response, Result<?> result) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
