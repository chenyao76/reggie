package com.itheima.reggie.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itheima.reggie.entity.User;

/**
 * 客户端用户 Service 接口
 */
public interface UserService extends IService<User> {

    /**
     * 按手机号登录；手机号首次出现时自动注册为顾客账号。
     *
     * @param phone 手机号（已通过验证码校验）
     * @return 已存在或新注册的用户
     */
    User loginByPhone(String phone);
}
