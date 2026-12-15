package com.itheima.reggie.vo;

import com.itheima.reggie.entity.User;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 用户端登录结果：token 采用用户端密钥签名。
 */
@Data
@AllArgsConstructor
public class UserLoginVO {

    private String token;
    private User user;
}
