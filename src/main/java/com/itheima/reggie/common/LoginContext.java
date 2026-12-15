package com.itheima.reggie.common;

/**
 * 基于 ThreadLocal 的当前请求身份传递。
 *
 * <p>拦截器 preHandle 写入，Controller / Service 直接读取，afterCompletion 清理，
 * 避免线程复用导致的身份串号。</p>
 */
public final class LoginContext {

    private static final ThreadLocal<LoginIdentity> HOLDER = new ThreadLocal<>();

    private LoginContext() {
    }

    public static void set(LoginIdentity identity) {
        HOLDER.set(identity);
    }

    public static LoginIdentity get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /** 获取当前登录 id，未登录时抛业务异常（4001） */
    public static Long requireId() {
        LoginIdentity identity = get();
        if (identity == null) {
            throw new BusinessException("请先登录");
        }
        return identity.getId();
    }

    /** 获取当前登录账号（管理端用户名 / 顾客手机号） */
    public static String requireAccount() {
        LoginIdentity identity = get();
        if (identity == null) {
            throw new BusinessException("请先登录");
        }
        return identity.getAccount();
    }
}
