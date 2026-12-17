package com.itheima.reggie.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itheima.reggie.common.BusinessException;
import com.itheima.reggie.common.EmployeePasswordPolicy;
import com.itheima.reggie.common.LoginContext;
import com.itheima.reggie.common.ResultCode;
import com.itheima.reggie.entity.Employee;
import com.itheima.reggie.mapper.EmployeeMapper;
import com.itheima.reggie.service.EmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端员工登录与密码管理。
 *
 * <p>密码使用 BCrypt 哈希；失败锁定规则：15 分钟内连续失败 5 次即锁定 15 分钟，
 * 锁定期间即使密码正确也拒绝登录，成功后清零。</p>
 */
@Slf4j
@Service
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements EmployeeService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long FAIL_WINDOW_MINUTES = 15;
    private static final long LOCK_MINUTES = 15;

    private final PasswordEncoder passwordEncoder;

    public EmployeeServiceImpl(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Employee login(String username, String rawPassword) {
        if (username == null || username.trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_EMPTY.getCode(), "用户名不能为空");
        }
        String loginName = username.trim();

        LambdaQueryWrapper<Employee> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Employee::getUsername, loginName);
        Employee emp = getOne(queryWrapper);

        // 账号不存在与密码错误返回同一提示，避免账号枚举
        if (emp == null) {
            log.info("登录失败：用户名 {} 不存在", loginName);
            throw new BusinessException("用户名或密码错误");
        }

        LocalDateTime now = LocalDateTime.now();
        if (emp.getLockUntil() != null) {
            if (now.isBefore(emp.getLockUntil())) {
                long remainSeconds = Math.max(1, Duration.between(now, emp.getLockUntil()).getSeconds());
                throw new BusinessException("账号已锁定，请 " + remainSeconds + " 秒后再试");
            }
            clearLoginFailure(emp.getId());
            emp.setFailedAttempts(0);
            emp.setFirstFailTime(null);
            emp.setLockUntil(null);
        }

        boolean matched = rawPassword != null && passwordEncoder.matches(rawPassword, emp.getPassword());
        if (!matched) {
            throw new BusinessException(handleLoginFailure(emp, now));
        }

        if (emp.getStatus() != null && emp.getStatus() == 0) {
            throw new BusinessException("账号已被禁用，请联系管理员");
        }

        clearLoginFailure(emp.getId());
        emp.setFailedAttempts(0);
        emp.setFirstFailTime(null);
        emp.setLockUntil(null);
        return emp;
    }

    @Override
    public void changePassword(Long employeeId, String oldPassword, String newPassword) {
        if (employeeId == null) {
            throw new BusinessException("请先登录");
        }
        Employee emp = getById(employeeId);
        if (emp == null) {
            throw new BusinessException("员工不存在，请重新登录");
        }
        if (oldPassword == null || oldPassword.isEmpty()) {
            throw new BusinessException("原密码不能为空");
        }
        if (!passwordEncoder.matches(oldPassword, emp.getPassword())) {
            throw new BusinessException("原密码错误");
        }

        EmployeePasswordPolicy.validate(newPassword);
        if (passwordEncoder.matches(newPassword, emp.getPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }

        LambdaUpdateWrapper<Employee> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Employee::getId, employeeId)
                .set(Employee::getPassword, passwordEncoder.encode(newPassword))
                .set(Employee::getUpdateTime, LocalDateTime.now())
                .set(Employee::getUpdateUser, employeeId)
                .set(Employee::getFailedAttempts, 0)
                .set(Employee::getFirstFailTime, null)
                .set(Employee::getLockUntil, null);
        update(updateWrapper);
        log.info("员工 id={} 修改密码成功（BCrypt）", employeeId);
    }

    @Override
    public List<Employee> queryByNameAndStatus(String name, Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new BusinessException("状态值不正确，仅支持 0（禁用）或 1（正常）");
        }
        String keyword = name == null ? null : name.trim();

        LambdaQueryWrapper<Employee> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(keyword != null && !keyword.isEmpty(), Employee::getName, keyword)
                .eq(status != null, Employee::getStatus, status)
                .orderByDesc(Employee::getId);
        return list(queryWrapper);
    }

    @Override
    public int updateStatusBatch(List<Long> ids, Integer status) {
        if (status == null || status != 0 && status != 1) {
            throw new BusinessException("状态值不正确，仅支持 0（禁用）或 1（正常）");
        }
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_EMPTY.getCode(), "请选择要操作的员工");
        }

        // 去空、去重并保持顺序，避免同一员工被更新多次
        Set<Long> idSet = ids.stream()
                .filter(id -> id != null)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (idSet.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_EMPTY.getCode(), "员工 id 不能为空");
        }

        // 更新前先查出目标账号，供日志打印用户名 / 姓名 / id 明细
        List<Employee> targets = listByIds(idSet);
        if (targets.isEmpty()) {
            throw new BusinessException("未找到对应的员工账号");
        }

        Long operatorId = LoginContext.get() == null ? null : LoginContext.requireId();
        LocalDateTime now = LocalDateTime.now();
        List<Employee> updates = new ArrayList<>(targets.size());
        for (Employee target : targets) {
            Employee update = new Employee();
            update.setId(target.getId());
            update.setStatus(status);
            update.setUpdateTime(now);
            update.setUpdateUser(operatorId);
            updates.add(update);
        }

        boolean ok = updateBatchById(updates);
        if (!ok) {
            throw new BusinessException("批量更新员工状态失败，请稍后重试");
        }

        String action = status == 1 ? "启用" : "停用";
        String detail = targets.stream()
                .map(e -> e.getUsername() + "(" + e.getName() + ", id=" + e.getId() + ")")
                .collect(Collectors.joining("、"));
        log.info("批量{}员工成功，共 {} 人：{}", action, targets.size(), detail);
        return targets.size();
    }

    /** 记录一次失败，必要时锁定账号，返回提示信息 */
    private String handleLoginFailure(Employee emp, LocalDateTime now) {
        int attempts = emp.getFailedAttempts() == null ? 0 : emp.getFailedAttempts();
        LocalDateTime firstFailTime = emp.getFirstFailTime();

        if (firstFailTime == null || now.isAfter(firstFailTime.plusMinutes(FAIL_WINDOW_MINUTES))) {
            attempts = 1;
            firstFailTime = now;
        } else {
            attempts += 1;
        }

        LambdaUpdateWrapper<Employee> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Employee::getId, emp.getId())
                .set(Employee::getFailedAttempts, attempts)
                .set(Employee::getFirstFailTime, firstFailTime)
                .set(Employee::getLockUntil, null);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LocalDateTime lockUntil = now.plusMinutes(LOCK_MINUTES);
            updateWrapper.set(Employee::getLockUntil, lockUntil);
            update(updateWrapper);
            log.warn("员工 {} 连续登录失败 {} 次，账号锁定至 {}", emp.getUsername(), attempts, lockUntil);
            return "密码错误，连续登录失败 " + MAX_FAILED_ATTEMPTS + " 次，账号已锁定 " + LOCK_MINUTES + " 分钟";
        }

        update(updateWrapper);
        return "密码错误，还可尝试 " + (MAX_FAILED_ATTEMPTS - attempts) + " 次";
    }

    /** 显式 set null 清空失败记录，避免 MyBatis-Plus 默认忽略 null */
    private void clearLoginFailure(Long employeeId) {
        LambdaUpdateWrapper<Employee> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Employee::getId, employeeId)
                .set(Employee::getFailedAttempts, 0)
                .set(Employee::getFirstFailTime, null)
                .set(Employee::getLockUntil, null);
        update(updateWrapper);
    }
}
