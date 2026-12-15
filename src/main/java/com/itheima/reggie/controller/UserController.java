package com.itheima.reggie.controller;

import com.itheima.reggie.common.JwtTokenProvider;
import com.itheima.reggie.common.LoginContext;
import com.itheima.reggie.common.LoginIdentity;
import com.itheima.reggie.common.Result;
import com.itheima.reggie.dto.SendCodeRequest;
import com.itheima.reggie.dto.UserLoginRequest;
import com.itheima.reggie.entity.User;
import com.itheima.reggie.service.UserService;
import com.itheima.reggie.service.UserVerificationService;
import com.itheima.reggie.vo.UserLoginVO;
import com.itheima.reggie.vo.VerificationCodeVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 兼容旧路径的顾客接口，内部委托给同一套 Service，返回同样的统一 Result。
 * 新代码请直接使用 {@link UserAuthController}。
 */
@Deprecated
@RestController
@RequestMapping("/user")
public class UserController {

    private final UserService userService;
    private final UserVerificationService verificationService;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${reggie.demo.enabled:true}")
    private boolean demoMode;

    public UserController(UserService userService,
                          UserVerificationService verificationService,
                          JwtTokenProvider jwtTokenProvider) {
        this.userService = userService;
        this.verificationService = verificationService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/sendMsg")
    public Result<VerificationCodeVO> sendMsg(@Valid @RequestBody SendCodeRequest request) {
        String code = verificationService.sendCode(request.getPhone());
        return Result.success(new VerificationCodeVO(
                demoMode ? code : null, demoMode, verificationService.getCodeTtlSeconds()));
    }

    @PostMapping("/login")
    public Result<UserLoginVO> login(@Valid @RequestBody UserLoginRequest request) {
        verificationService.verifyCode(request.getPhone(), request.getCode());
        User user = userService.loginByPhone(request.getPhone());
        String token = jwtTokenProvider.createToken(user.getId(), LoginIdentity.ROLE_USER, user.getPhone());
        return Result.success(new UserLoginVO(token, user));
    }

    @GetMapping("/current")
    public Result<User> current() {
        return Result.success(userService.getById(LoginContext.requireId()));
    }

    @PostMapping("/logout")
    public Result<String> logout() {
        LoginContext.clear();
        return Result.success("退出成功");
    }
}
