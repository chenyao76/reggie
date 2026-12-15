package com.itheima.reggie;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 瑞吉外卖启动类
 */
@Slf4j
@SpringBootApplication
@ServletComponentScan
@EnableTransactionManagement
public class ReggieApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReggieApplication.class, args);
        log.info("瑞吉外卖项目启动成功");
        log.info("管理端登录：http://localhost:8080/backend/page/login/login.html（接口 /admin/auth/login）");
        log.info("用户端登录：http://localhost:8080/front/page/login/login.html（接口 /user/auth/login）");
    }
}
