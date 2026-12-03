package com.itheima.reggie.common;

import java.util.regex.Pattern;

/**
 * 员工密码复杂性策略。
 *
 * <p>要求：员工密码必须同时包含英文字母和数字，长度 6～20 位。
 * 该策略在员工设置 / 修改密码时由后端强制执行；登录页只是对纯数字或
 * 纯英文输入给出“密码复杂性太低”的即时提示，登录结果仍以后端的密码
 * 匹配与账号锁定状态为准。</p>
 */
public final class EmployeePasswordPolicy {

    /** 密码最小长度 */
    public static final int MIN_LENGTH = 6;

    /** 密码最大长度 */
    public static final int MAX_LENGTH = 20;

    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");

    private static final Pattern HAS_DIGIT = Pattern.compile("\\d");

    private EmployeePasswordPolicy() {
    }

    /**
     * 校验密码是否符合复杂性要求，不符合时抛出业务异常。
     *
     * @param password 明文密码
     * @throws BusinessException 密码为空、长度不合规或复杂性不足
     */
    public static void validate(String password) {
        if (password == null || password.isEmpty()) {
            throw new BusinessException("密码不能为空");
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BusinessException("密码长度须为 " + MIN_LENGTH + "～" + MAX_LENGTH + " 位");
        }
        if (isLowComplexity(password)) {
            throw new BusinessException("密码复杂性太低，须同时包含英文字母和数字");
        }
    }

    /**
     * 判断密码是否“过于简单”：不含英文字母，或不含数字。
     * 空密码不在此判断范围内。
     */
    public static boolean isLowComplexity(String password) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        return !HAS_LETTER.matcher(password).find() || !HAS_DIGIT.matcher(password).find();
    }
}
