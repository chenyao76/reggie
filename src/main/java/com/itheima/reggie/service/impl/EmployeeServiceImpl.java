package com.itheima.reggie.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itheima.reggie.common.BusinessException;
import com.itheima.reggie.common.EmployeePasswordPolicy;
import com.itheima.reggie.entity.Employee;
import com.itheima.reggie.mapper.EmployeeMapper;
import com.itheima.reggie.service.EmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 员工 Service 实现类。
 *
 * <p>登录失败锁定规则：从本轮首次失败开始计时，同一员工在 15 分钟内连续失败
 * 5 次，则从第 5 次起锁定 15 分钟；锁定期间即使输入正确密码也无法登录；
 * 登录成功后失败次数与锁定时间全部清零。</p>
 *
 * <p>注意：login 方法没有加事务，因为失败时需要在抛出业务异常之前把失败次数
 * 提交到数据库；若加上事务，异常回滚会导致计数丢失。</p>
 */
@Slf4j
@Service
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements EmployeeService {

    /** 触发锁定的连续失败次数 */
    private static final int MAX_FAILED_ATTEMPTS = 5;

    /** 失败计数窗口（分钟）：从本轮首次失败开始计时 */
    private static final long FAIL_WINDOW_MINUTES = 15;

    /** 锁定持续时间（分钟） */
    private static final long LOCK_MINUTES = 15;

    @Override
    public Employee login(String username, String rawPassword) {
        LambdaQueryWrapper<Employee> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Employee::getUsername, username);
        Employee emp = getOne(queryWrapper);

        // 账号不存在时不记录失败次数，避免恶意探测用户名
        if (emp == null) {
            log.info("登录失败：用户名 {} 不存在", username);
            throw new BusinessException("登录失败");
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. 账号锁定校验：锁定期间正确密码也不能登录
        if (emp.getLockUntil() != null) {
            if (now.isBefore(emp.getLockUntil())) {
                long remainSeconds = Math.max(1, Duration.between(now, emp.getLockUntil()).getSeconds());
                log.info("登录失败：账号 {} 处于锁定状态，剩余 {} 秒", username, remainSeconds);
                throw new BusinessException("账号已锁定，请 " + remainSeconds + " 秒后再试");
            }
            // 锁定已到期，清零后按新一轮失败计数处理
            clearLoginFailure(emp.getId());
            emp.setFailedAttempts(0);
            emp.setFirstFailTime(null);
            emp.setLockUntil(null);
        }

        // 2. 密码比对
        String password = DigestUtils.md5DigestAsHex(rawPassword.getBytes(StandardCharsets.UTF_8));
        if (!emp.getPassword().equals(password)) {
            handleLoginFailure(emp, now);
        }

        // 3. 账号状态校验（密码正确但账号被禁用）
        if (emp.getStatus() != null && emp.getStatus() == 0) {
            log.info("登录失败：账号 {} 已被禁用", username);
            throw new BusinessException("账号已被禁用，请联系管理员");
        }

        // 4. 登录成功：清除本轮的失败次数与锁定时间
        if ((emp.getFailedAttempts() != null && emp.getFailedAttempts() > 0)
                || emp.getFirstFailTime() != null || emp.getLockUntil() != null) {
            clearLoginFailure(emp.getId());
        }
        emp.setFailedAttempts(0);
        emp.setFirstFailTime(null);
        emp.setLockUntil(null);
        return emp;
    }

    /**
     * 记录一次登录失败，必要时锁定账号，并抛出业务异常。
     * 该方法一定会抛出异常，调用处无需继续执行。
     */
    private void handleLoginFailure(Employee emp, LocalDateTime now) {
        int attempts = emp.getFailedAttempts() == null ? 0 : emp.getFailedAttempts();
        LocalDateTime firstFailTime = emp.getFirstFailTime();

        // 首次失败或已超出 15 分钟窗口，重新开始计数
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

        // 达到 5 次：从第 5 次起锁定 15 分钟
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LocalDateTime lockUntil = now.plusMinutes(LOCK_MINUTES);
            updateWrapper.set(Employee::getLockUntil, lockUntil);
            update(updateWrapper);
            log.warn("员工 {} 在 15 分钟内连续登录失败 {} 次，账号锁定至 {}",
                    emp.getUsername(), attempts, lockUntil);
            throw new BusinessException("连续登录失败 " + MAX_FAILED_ATTEMPTS + " 次，账号已锁定 " + LOCK_MINUTES + " 分钟");
        }

        update(updateWrapper);
        log.info("员工 {} 登录失败，本轮已失败 {}/{} 次", emp.getUsername(), attempts, MAX_FAILED_ATTEMPTS);
        throw new BusinessException("登录失败，还可尝试 " + (MAX_FAILED_ATTEMPTS - attempts) + " 次");
    }

    /**
     * 清零失败次数、首次失败时间和锁定截止时间。
     * 使用 UpdateWrapper 显式 set null，避免 MyBatis-Plus 默认忽略 null 字段。
     */
    private void clearLoginFailure(Long employeeId) {
        LambdaUpdateWrapper<Employee> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Employee::getId, employeeId)
                .set(Employee::getFailedAttempts, 0)
                .set(Employee::getFirstFailTime, null)
                .set(Employee::getLockUntil, null);
        update(updateWrapper);
    }

    @Override
    public void updatePassword(Long employeeId, String oldPassword, String newPassword) {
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

        String oldDigest = DigestUtils.md5DigestAsHex(oldPassword.getBytes(StandardCharsets.UTF_8));
        if (!emp.getPassword().equals(oldDigest)) {
            throw new BusinessException("原密码错误");
        }

        // 设置新密码时强制执行复杂性策略
        EmployeePasswordPolicy.validate(newPassword);
        if (newPassword.equals(oldPassword)) {
            throw new BusinessException("新密码不能与原密码相同");
        }

        String newDigest = DigestUtils.md5DigestAsHex(newPassword.getBytes(StandardCharsets.UTF_8));
        LambdaUpdateWrapper<Employee> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Employee::getId, employeeId)
                .set(Employee::getPassword, newDigest)
                .set(Employee::getUpdateTime, LocalDateTime.now())
                .set(Employee::getUpdateUser, employeeId)
                .set(Employee::getFailedAttempts, 0)
                .set(Employee::getFirstFailTime, null)
                .set(Employee::getLockUntil, null);
        update(updateWrapper);
        log.info("员工 id={} 修改密码成功，新密码含字母和数字", employeeId);
    }
}
