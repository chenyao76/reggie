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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 用户端认证：手机号 + 验证码登录，新用户首次登录自动注册。
 *
 * <p>演示模式（reggie.demo.enabled=true）下发码接口会回显验证码，
 * 方便课堂直接跑通流程；生产环境应关闭回显并接入短信服务。</p>
 */
@Slf4j
@RestController
@RequestMapping("/user/auth")
public class UserAuthController {

    private final UserService userService;
    private final UserVerificationService verificationService;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${reggie.demo.enabled:true}")
    private boolean demoMode;

    public UserAuthController(UserService userService,
                              UserVerificationService verificationService,
                              JwtTokenProvider jwtTokenProvider) {
        this.userService = userService;
        this.verificationService = verificationService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /** 获取验证码：必填手机号为空返回 400，格式错误返回 4001 */
    @PostMapping("/sendCode")
    public Result<VerificationCodeVO> sendCode(@Valid @RequestBody SendCodeRequest request) {
        String phone = request.getPhone();
        String code = verificationService.sendCode(phone);
        VerificationCodeVO vo = new VerificationCodeVO(
                demoMode ? code : null, demoMode, verificationService.getCodeTtlSeconds());
        log.info("用户端发码成功，手机号 {}，演示模式={}", phone, demoMode);
        return Result.success(demoMode ? "验证码已生成（演示模式回显）" : "验证码已发送", vo);
    }

    /** 验证码登录：校验通过后自动注册，返回用户端 JWT */
    @PostMapping("/login")
    public Result<UserLoginVO> login(@Valid @RequestBody UserLoginRequest request) {
        String phone = request.getPhone();
        verificationService.verifyCode(phone, request.getCode());

        User user = userService.loginByPhone(phone);
        String token = jwtTokenProvider.createToken(user.getId(), LoginIdentity.ROLE_USER, phone);
        log.info("用户端登录成功：手机号 {}，用户 id={}", phone, user.getId());
        return Result.success(new UserLoginVO(token, user));
    }

    /** 当前登录用户：身份由拦截器从 JWT 解析后写入 ThreadLocal */
    @GetMapping("/current")
    public Result<User> current() {
        User user = userService.getById(LoginContext.requireId());
        if (user == null) {
            throw new com.itheima.reggie.common.BusinessException("用户不存在，请重新登录");
        }
        return Result.success(user);
    }

    /** 退出：JWT 无服务端会话，清除当前线程身份即可，前端同时丢弃 token */
    @PostMapping("/logout")
    public Result<String> logout() {
        LoginContext.clear();
        return Result.success("退出成功");
    }
}
