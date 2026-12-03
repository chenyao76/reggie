package com.itheima.reggie.controller;

import com.itheima.reggie.common.R;
import com.itheima.reggie.entity.Employee;
import com.itheima.reggie.service.EmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 员工管理
 */
@Slf4j
@RestController
@RequestMapping("/employee")
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;

    /**
     * 员工登录
     * 1. 根据用户名查询员工
     * 2. 校验账号是否处于锁定状态（锁定期间正确密码也无法登录）
     * 3. 比对 MD5 密码，失败时累计次数，15 分钟内连续 5 次则锁定 15 分钟
     * 4. 登录成功后将员工 id 存入 Session，并清零失败记录
     */
    @PostMapping("/login")
    public R<Employee> login(HttpServletRequest request, @RequestBody Employee employee) {
        String username = employee.getUsername();
        String password = employee.getPassword();

        if (!StringUtils.hasLength(username) || !StringUtils.hasLength(password)) {
            return R.error("用户名或密码不能为空");
        }

        Employee emp = employeeService.login(username, password);

        request.getSession().setAttribute("employee", emp.getId());
        log.info("员工 {} 登录成功，id={}", emp.getUsername(), emp.getId());
        return R.success(emp);
    }

    /**
     * 修改密码（登录后可用）。
     * 新密码由后端按 EmployeePasswordPolicy 校验：须同时包含英文字母和数字。
     * 修改成功后清除当前会话，要求员工使用新密码重新登录。
     */
    @PostMapping("/updatePassword")
    public R<String> updatePassword(HttpServletRequest request, @RequestBody Map<String, String> params) {
        Long employeeId = (Long) request.getSession().getAttribute("employee");
        if (employeeId == null) {
            return R.error("NOTLOGIN");
        }
        String oldPassword = params.get("oldPassword");
        String newPassword = params.get("newPassword");
        if (!StringUtils.hasLength(oldPassword) || !StringUtils.hasLength(newPassword)) {
            return R.error("原密码和新密码不能为空");
        }

        employeeService.updatePassword(employeeId, oldPassword, newPassword);
        request.getSession().removeAttribute("employee");
        log.info("员工 id={} 修改密码成功，当前会话已失效", employeeId);
        return R.success("密码修改成功，请重新登录");
    }

    /**
     * 员工退出：清除 Session 中保存的登录状态
     */
    @PostMapping("/logout")
    public R<String> logout(HttpServletRequest request) {
        request.getSession().removeAttribute("employee");
        return R.success("退出成功");
    }
}
