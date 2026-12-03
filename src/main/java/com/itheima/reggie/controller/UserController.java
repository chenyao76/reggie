package com.itheima.reggie.controller;

import com.itheima.reggie.common.R;
import com.itheima.reggie.entity.User;
import com.itheima.reggie.service.UserService;
import com.itheima.reggie.service.UserVerificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 客户端（顾客）登录与账号相关接口
 */
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private UserVerificationService userVerificationService;

    /**
     * 获取登录验证码。
     * 实验环境没有接入短信服务，验证码通过 data 字段直接返回给页面展示。
     */
    @PostMapping("/sendMsg")
    public R<String> sendMsg(@RequestBody Map<String, String> params, HttpSession session) {
        String phone = params.get("phone");
        String code = userVerificationService.sendCode(phone, session);
        log.info("已为手机号 {} 生成登录验证码 {}", phone, code);
        return R.success(code);
    }

    /**
     * 顾客登录：手机号 + 验证码。
     * 验证码通过后按手机号查询用户，不存在则自动注册；登录成功将用户 id 存入 Session。
     */
    @PostMapping("/login")
    public R<User> login(@RequestBody Map<String, String> params, HttpSession session) {
        String phone = params.get("phone");
        String code = params.get("code");

        userVerificationService.verifyCode(phone, code, session);

        User user = userService.loginByPhone(phone);
        session.setAttribute("user", user.getId());
        log.info("顾客 {}（手机号 {}）验证码登录成功，id={}", user.getName(), phone, user.getId());
        return R.success(user);
    }

    /**
     * 获取当前登录的顾客信息（用于客户端首页校验会话）
     */
    @GetMapping("/current")
    public R<User> current(HttpSession session) {
        Long userId = (Long) session.getAttribute("user");
        if (userId == null) {
            return R.error("NOTLOGIN");
        }
        User user = userService.getById(userId);
        if (user == null) {
            session.removeAttribute("user");
            return R.error("用户不存在，请重新登录");
        }
        return R.success(user);
    }

    /**
     * 顾客退出登录
     */
    @PostMapping("/logout")
    public R<String> logout(HttpServletRequest request) {
        request.getSession().removeAttribute("user");
        return R.success("退出成功");
    }
}
