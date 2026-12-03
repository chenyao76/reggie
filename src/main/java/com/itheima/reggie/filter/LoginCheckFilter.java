package com.itheima.reggie.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.util.AntPathMatcher;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 检查用户是否已经完成登录
 */
@Slf4j
@WebFilter(filterName = "loginCheckFilter", urlPatterns = "/*")
public class LoginCheckFilter implements Filter {

    /** 路径匹配器，支持通配符 */
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /**
     * 不需要登录就可以访问的路径
     */
    private static final String[] WHITE_LIST = new String[]{
            "/employee/login",
            "/employee/logout",
            "/backend/**",
            "/front/**",
            "/common/**",
            "/user/sendMsg",
            "/user/login",
            "/user/logout"
    };

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        // 1. 获取本次请求的 URI
        String requestURI = request.getRequestURI();
        log.info("拦截到请求：{}", requestURI);

        // 2. 判断本次请求是否需要登录处理
        if (check(WHITE_LIST, requestURI)) {
            log.info("本次请求 {} 不需要处理，直接放行", requestURI);
            chain.doFilter(request, response);
            return;
        }

        // 3. 分端判断登录状态：/user/** 校验顾客 Session，其余接口校验员工 Session
        HttpSession session = request.getSession();
        if (requestURI.startsWith("/user/")) {
            Object userId = session.getAttribute("user");
            if (userId != null) {
                log.info("顾客已登录，顾客 id 为：{}，放行 {}", userId, requestURI);
                chain.doFilter(request, response);
                return;
            }
        } else {
            Object employeeId = session.getAttribute("employee");
            if (employeeId != null) {
                log.info("员工已登录，员工 id 为：{}，放行 {}", employeeId, requestURI);
                chain.doFilter(request, response);
                return;
            }
        }

        // 4. 未登录：通过输出流向客户端响应 JSON 数据，前端拦截 NOTLOGIN 后跳转登录页
        log.info("用户未登录，请求 {} 被拦截", requestURI);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":0,\"msg\":\"NOTLOGIN\",\"data\":null}");
    }

    /**
     * 路径匹配，检查本次请求是否需要放行
     */
    private boolean check(String[] urls, String requestURI) {
        for (String url : urls) {
            if (PATH_MATCHER.match(url, requestURI)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void destroy() {
    }
}
