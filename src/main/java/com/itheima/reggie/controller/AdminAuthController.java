package com.itheima.reggie.controller;

import com.itheima.reggie.common.BusinessException;
import com.itheima.reggie.common.JwtTokenProvider;
import com.itheima.reggie.common.LoginContext;
import com.itheima.reggie.common.LoginIdentity;
import com.itheima.reggie.common.Result;
import com.itheima.reggie.dto.AdminLoginRequest;
import com.itheima.reggie.dto.ChangePasswordRequest;
import com.itheima.reggie.entity.Employee;
import com.itheima.reggie.service.EmployeeService;
import com.itheima.reggie.vo.AdminLoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 管理端认证：账号 + BCrypt 密码登录，返回管理端专用 JWT。
 */
@Slf4j
@RestController
@RequestMapping("/admin/auth")
public class AdminAuthController {

    private final EmployeeService employeeService;
    private final JwtTokenProvider jwtTokenProvider;

    public AdminAuthController(EmployeeService employeeService, JwtTokenProvider jwtTokenProvider) {
        this.employeeService = employeeService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /** 登录：必填项为空返回 400，密码错误 / 锁定返回 4001 */
    @PostMapping("/login")
    public Result<AdminLoginVO> login(@Valid @RequestBody AdminLoginRequest request) {
        Employee employee = employeeService.login(request.getUsername(), request.getPassword());
        String token = jwtTokenProvider.createToken(employee.getId(), LoginIdentity.ROLE_ADMIN, employee.getUsername());
        log.info("管理端登录成功：用户名 {}", employee.getUsername());
        return Result.success(new AdminLoginVO(token, employee));
    }

    /** 当前登录员工 */
    @GetMapping("/current")
    public Result<Employee> current() {
        Employee employee = employeeService.getById(LoginContext.requireId());
        if (employee == null) {
            throw new BusinessException("员工不存在，请重新登录");
        }
        return Result.success(employee);
    }

    /** 修改密码：原密码 BCrypt 校验，新密码需符合复杂性策略 */
    @PostMapping("/changePassword")
    public Result<String> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        employeeService.changePassword(LoginContext.requireId(),
                request.getOldPassword(), request.getNewPassword());
        // JWT 无服务端会话；前端收到成功后应删除本地 token 并重新登录
        return Result.success("密码修改成功，请使用新密码重新登录");
    }

    /** 退出登录 */
    @PostMapping("/logout")
    public Result<String> logout() {
        LoginContext.clear();
        return Result.success("退出成功");
    }
}
