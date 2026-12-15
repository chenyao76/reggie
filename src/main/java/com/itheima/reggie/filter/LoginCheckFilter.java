package com.itheima.reggie.filter;

/**
 * 已废弃：旧的 Session 登录校验过滤器。
 *
 * <p>认证已改用 JWT + {@link com.itheima.reggie.interceptor.AuthInterceptor}：
 * 拦截器按路径选择用户端 / 管理端双密钥验签，并通过
 * {@link com.itheima.reggie.common.LoginContext} 传递身份。
 * 本类保留仅作为历史对照，未注册为 Filter，不参与任何请求处理。</p>
 */
@Deprecated
public class LoginCheckFilter {
}
