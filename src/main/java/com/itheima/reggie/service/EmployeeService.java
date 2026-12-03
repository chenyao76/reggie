package com.itheima.reggie.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itheima.reggie.entity.Employee;

/**
 * 员工 Service 接口
 * 继承 IService 后即可使用 MyBatis-Plus 提供的通用业务层方法
 */
public interface EmployeeService extends IService<Employee> {

    /**
     * 员工登录：校验密码与账号锁定状态，并维护连续失败次数。
     *
     * @param username    用户名
     * @param rawPassword 页面提交的明文密码
     * @return 登录成功的员工
     * @throws com.itheima.reggie.common.BusinessException 登录失败、账号被锁定或被禁用
     */
    Employee login(String username, String rawPassword);

    /**
     * 修改员工密码，新密码须符合 {@link com.itheima.reggie.common.EmployeePasswordPolicy}。
     *
     * @param employeeId  当前登录员工 id
     * @param oldPassword 原密码（明文）
     * @param newPassword 新密码（明文）
     */
    void updatePassword(Long employeeId, String oldPassword, String newPassword);
}
