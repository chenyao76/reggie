package com.itheima.reggie.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itheima.reggie.entity.Employee;

import java.util.List;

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

    /**
     * 按姓名（模糊匹配）和状态查询员工，两个条件都可省略：
     * name 为 null 或空白时不按姓名过滤，status 为 null 时不按状态过滤。
     *
     * @param name   姓名关键字，模糊匹配
     * @param status 状态：0 禁用，1 正常
     * @return 按 id 倒序排列的员工列表
     * @throws com.itheima.reggie.common.BusinessException status 非 0/1 时（4001）
     */
    List<Employee> queryByNameAndStatus(String name, Integer status);

    /**
     * 批量启用/停用员工：按 ids 全量更新员工状态，并在更新前后打印被操作账号明细。
     *
     * @param ids    要操作的员工 id 列表，不能为空
     * @param status 目标状态：0 禁用，1 正常
     * @return 实际更新的员工数量
     * @throws com.itheima.reggie.common.BusinessException ids 为空（400）；
     *                                                  status 非 0/1、id 不存在（4001）
     */
    int updateStatusBatch(List<Long> ids, Integer status);
}
