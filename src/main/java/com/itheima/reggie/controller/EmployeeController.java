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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 兼容旧路径的员工接口，内部委托给同一套 Service，返回同样的统一 Result。
 * 新代码请直接使用 {@link AdminAuthController}。
 */
@Deprecated
@RestController
@RequestMapping("/employee")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final JwtTokenProvider jwtTokenProvider;

    public EmployeeController(EmployeeService employeeService, JwtTokenProvider jwtTokenProvider) {
        this.employeeService = employeeService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/login")
    public Result<AdminLoginVO> login(@Valid @RequestBody AdminLoginRequest request) {
        Employee employee = employeeService.login(request.getUsername(), request.getPassword());
        String token = jwtTokenProvider.createToken(employee.getId(), LoginIdentity.ROLE_ADMIN, employee.getUsername());
        return Result.success(new AdminLoginVO(token, employee));
    }

    @GetMapping("/current")
    public Result<Employee> current() {
        Employee employee = employeeService.getById(LoginContext.requireId());
        if (employee == null) {
            throw new BusinessException("员工不存在，请重新登录");
        }
        return Result.success(employee);
    }

    @PostMapping("/updatePassword")
    public Result<String> updatePassword(@Valid @RequestBody ChangePasswordRequest request) {
        employeeService.changePassword(LoginContext.requireId(),
                request.getOldPassword(), request.getNewPassword());
        return Result.success("密码修改成功，请使用新密码重新登录");
    }

    @PostMapping("/logout")
    public Result<String> logout() {
        LoginContext.clear();
        return Result.success("退出成功");
    }
}
