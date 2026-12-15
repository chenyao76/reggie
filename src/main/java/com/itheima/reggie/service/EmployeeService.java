package com.itheima.reggie.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itheima.reggie.entity.Employee;

/**
 * 管理端员工 Service。
 */
public interface EmployeeService extends IService<Employee> {

    /**
     * 账号密码登录：BCrypt 校验，维护 15 分钟内连续 5 次失败锁定 15 分钟的规则。
     *
     * @throws com.itheima.reggie.common.BusinessException 400 用户名为空；4001 密码错误/锁定/禁用
     */
    Employee login(String username, String rawPassword);

    /**
     * 修改密码：BCrypt 校验原密码，新密码必须符合复杂性策略并重新哈希。
     */
    void changePassword(Long employeeId, String oldPassword, String newPassword);
}
