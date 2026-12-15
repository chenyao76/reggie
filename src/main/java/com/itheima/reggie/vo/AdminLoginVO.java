package com.itheima.reggie.vo;

import com.itheima.reggie.entity.Employee;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 管理端登录结果：token 采用管理端密钥签名。
 */
@Data
@AllArgsConstructor
public class AdminLoginVO {

    private String token;
    private Employee employee;
}
