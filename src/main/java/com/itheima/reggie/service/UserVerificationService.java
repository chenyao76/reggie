package com.itheima.reggie.service;

import com.itheima.reggie.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * 客户端登录验证码服务。
 *
 * <p>使用 SecureRandom 生成 0～999999 的随机数，再用 %06d 格式化为六位字符串
 * （保留前导零）。验证码绑定手机号和当前会话，默认 5 分钟有效；同一会话需
 * 间隔 60 秒才能重新获取。本实验没有接入真实短信通道，验证码会写入日志并
 * 直接返回给前端，便于测试。</p>
 */
@Slf4j
@Service
public class UserVerificationService {

    /** Session 中保存验证码相关数据的键 */
    private static final String SESSION_CODE = "userLoginCode";
    private static final String SESSION_PHONE = "userLoginPhone";
    private static final String SESSION_EXPIRE_AT = "userLoginCodeExpireAt";
    private static final String SESSION_LAST_SEND_AT = "userLoginCodeLastSendAt";

    /** 中国大陆手机号格式 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 验证码有效期（秒），默认 5 分钟 */
    @Value("${reggie.login.code-ttl-seconds:300}")
    private long codeTtlSeconds;

    /** 同一会话两次获取验证码的最小间隔（秒），默认 60 秒 */
    @Value("${reggie.login.code-send-interval-seconds:60}")
    private long sendIntervalSeconds;

    /**
     * 生成并保存六位随机验证码。
     *
     * @param phone   手机号
     * @param session 当前会话
     * @return 六位验证码（测试环境直接返回给前端展示）
     * @throws BusinessException 手机号格式错误或发送过于频繁
     */
    public String sendCode(String phone, HttpSession session) {
        validatePhone(phone);

        long now = System.currentTimeMillis();
        Object lastSendAt = session.getAttribute(SESSION_LAST_SEND_AT);
        if (lastSendAt instanceof Long) {
            long intervalMillis = sendIntervalSeconds * 1000L;
            long elapsed = now - (Long) lastSendAt;
            if (elapsed < intervalMillis) {
                long waitSeconds = (intervalMillis - elapsed + 999) / 1000;
                throw new BusinessException("验证码发送过于频繁，请 " + waitSeconds + " 秒后再试");
            }
        }

        // 生成 0～999999 的随机数，格式化为六位，保留前导零
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));

        session.setAttribute(SESSION_PHONE, phone);
        session.setAttribute(SESSION_CODE, code);
        session.setAttribute(SESSION_EXPIRE_AT, now + codeTtlSeconds * 1000L);
        session.setAttribute(SESSION_LAST_SEND_AT, now);

        log.info("手机号 {} 获取登录验证码：{}（{} 秒内有效）", phone, code, codeTtlSeconds);
        return code;
    }

    /**
     * 校验验证码：必须与当前会话中保存的手机号、验证码一致且未过期。
     * 校验通过后验证码立即失效（一次性使用）。
     *
     * @throws BusinessException 未获取验证码、手机号不匹配、验证码错误或已过期
     */
    public void verifyCode(String phone, String code, HttpSession session) {
        if (phone == null || phone.isEmpty()) {
            throw new BusinessException("手机号不能为空");
        }
        if (code == null || code.isEmpty()) {
            throw new BusinessException("验证码不能为空");
        }

        Object savedPhone = session.getAttribute(SESSION_PHONE);
        Object savedCode = session.getAttribute(SESSION_CODE);
        Object expireAt = session.getAttribute(SESSION_EXPIRE_AT);
        if (savedPhone == null || savedCode == null || expireAt == null) {
            throw new BusinessException("请先获取验证码");
        }
        if (!phone.equals(savedPhone)) {
            throw new BusinessException("验证码与手机号不匹配，请重新获取");
        }
        if (System.currentTimeMillis() > (Long) expireAt) {
            clearCode(session);
            throw new BusinessException("验证码已过期，请重新获取");
        }
        if (!code.equals(savedCode)) {
            throw new BusinessException("验证码错误");
        }

        // 验证成功后立即失效，防止重复使用
        clearCode(session);
    }

    private void validatePhone(String phone) {
        if (phone == null || phone.isEmpty()) {
            throw new BusinessException("手机号不能为空");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("手机号格式不正确");
        }
    }

    private void clearCode(HttpSession session) {
        session.removeAttribute(SESSION_CODE);
        session.removeAttribute(SESSION_PHONE);
        session.removeAttribute(SESSION_EXPIRE_AT);
        session.removeAttribute(SESSION_LAST_SEND_AT);
    }
}
