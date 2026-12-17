package com.itheima.reggie.controller;

import com.itheima.reggie.common.BusinessException;
import com.itheima.reggie.common.JwtTokenProvider;
import com.itheima.reggie.common.LoginContext;
import com.itheima.reggie.common.LoginIdentity;
import com.itheima.reggie.common.Result;
import com.itheima.reggie.dto.AdminLoginRequest;
import com.itheima.reggie.dto.BatchStatusRequest;
import com.itheima.reggie.dto.ChangePasswordRequest;
import com.itheima.reggie.entity.Employee;
import com.itheima.reggie.service.EmployeeService;
import com.itheima.reggie.vo.AdminLoginVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 员工接口：保留旧路径兼容，同时提供管理端按编号查询员工账号接口。
 * 认证相关逻辑请优先使用 {@link AdminAuthController}。
 */
@RestController
public class EmployeeController {

    private final EmployeeService employeeService;
    private final JwtTokenProvider jwtTokenProvider;

    public EmployeeController(EmployeeService employeeService, JwtTokenProvider jwtTokenProvider) {
        this.employeeService = employeeService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/employee/login")
    public Result<AdminLoginVO> login(@Valid @RequestBody AdminLoginRequest request) {
        Employee employee = employeeService.login(request.getUsername(), request.getPassword());
        String token = jwtTokenProvider.createToken(employee.getId(), LoginIdentity.ROLE_ADMIN, employee.getUsername());
        return Result.success(new AdminLoginVO(token, employee));
    }

    @GetMapping("/employee/current")
    public Result<Employee> current() {
        Employee employee = employeeService.getById(LoginContext.requireId());
        if (employee == null) {
            throw new BusinessException("员工不存在，请重新登录");
        }
        return Result.success(employee);
    }

    @PostMapping("/employee/updatePassword")
    public Result<String> updatePassword(@Valid @RequestBody ChangePasswordRequest request) {
        employeeService.changePassword(LoginContext.requireId(),
                request.getOldPassword(), request.getNewPassword());
        return Result.success("密码修改成功，请使用新密码重新登录");
    }

    @PostMapping("/employee/logout")
    public Result<String> logout() {
        LoginContext.clear();
        return Result.success("退出成功");
    }

    /**
     * 按编号查询员工账号。
     *
     * <p>路径位于 /admin/**，由管理端 JWT 拦截器保护：必须携带合法管理端 token；
     * 不带令牌会被拦截器直接挡下并返回 code=4001。Service 层复用已有的 getById()，
     * 返回前显式清空 password，避免 BCrypt 哈希随响应泄露。</p>
     */
    @GetMapping("/admin/employee/{id}")
    public Result<Employee> getById(@PathVariable Long id) {
        Employee employee = employeeService.getById(id);
        if (employee != null) {
            employee.setPassword(null);
        }
        return Result.success(employee);
    }

    /**
     * 按姓名（模糊匹配）和状态查询员工。
     *
     * <p>路径位于 /admin/**，由管理端 JWT 拦截器保护；name、status 均可省略，
     * 省略时不过滤该条件，status 仅接受 0（禁用）/ 1（正常）。
     * 返回前逐条清空 password，避免 BCrypt 哈希随响应泄露。</p>
     */
    @GetMapping("/admin/employee")
    public Result<List<Employee>> queryByNameAndStatus(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer status) {
        List<Employee> employees = employeeService.queryByNameAndStatus(name, status);
        employees.forEach(employee -> employee.setPassword(null));
        return Result.success(employees);
    }

    /**
     * 批量启用 / 停用员工：status=1 启用，status=0 停用。
     *
     * <p>路径位于旧版 /employee/**，同样由管理端 JWT 拦截器保护（必须携带合法管理端 token）。
     * 请求体只携带 ids 列表，{@code @NotEmpty} 校验为空时返回 code=400；
     * status 非法、id 不存在等业务失败返回 code=4001。更新明细由 Service 打印到控制台。</p>
     */
    @PostMapping("/employee/status/{status}")
    public Result<Integer> updateStatusBatch(@PathVariable Integer status,
                                             @Valid @RequestBody BatchStatusRequest request) {
        int updated = employeeService.updateStatusBatch(request.getIds(), status);
        String action = status == 1 ? "启用" : "停用";
        return Result.success("批量" + action + "成功，共 " + updated + " 人", updated);
    }
}
