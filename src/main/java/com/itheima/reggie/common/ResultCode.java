package com.itheima.reggie.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全项目统一状态码。不允许再出现 code = 1 / 0 / 401 等其他值。
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "成功"),

    /** 必填项没填 */
    PARAM_EMPTY(400, "参数不能为空"),

    /** 业务失败：填了但格式不对、账号密码错误、数据冲突、系统异常等 */
    BUSINESS_ERROR(4001, "业务处理失败");

    private final Integer code;
    private final String msg;

    public static boolean isEmptyCode(Integer code) {
        return PARAM_EMPTY.code.equals(code);
    }

    public static boolean isBusinessCode(Integer code) {
        return BUSINESS_ERROR.code.equals(code);
    }
}
