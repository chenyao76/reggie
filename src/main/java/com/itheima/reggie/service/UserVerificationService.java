package com.itheima.reggie.service;

import com.itheima.reggie.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 用户端登录验证码服务。
 *
 * <p>验证码按手机号保存在服务端内存（JWT 无 Session），默认 5 分钟有效，
 * 同一手机号 60 秒内不可重发；校验通过后立即失效，不能重复使用。
 * 演示模式下验证码还会随发码接口返回，方便课堂跑通流程。</p>
 */
@Slf4j
@Service
public class UserVerificationService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, CodeEntry> codes = new ConcurrentHashMap<>();

    @Value("${reggie.login.code-ttl-seconds:300}")
    private long codeTtlSeconds;

    @Value("${reggie.login.code-send-interval-seconds:60}")
    private long sendIntervalSeconds;

    /** 生成并保存六位验证码，返回给调用方（演示模式回显到页面） */
    public String sendCode(String phone) {
        validatePhone(phone);
        final long now = System.currentTimeMillis();

        return codes.compute(phone, (key, old) -> {
            if (old != null && now - old.lastSendAt < sendIntervalSeconds * 1000L) {
                long waitSeconds = (sendIntervalSeconds * 1000L - (now - old.lastSendAt) + 999) / 1000;
                throw new BusinessException("验证码发送过于频繁，请 " + waitSeconds + " 秒后再试");
            }
            String code = String.format("%06d", RANDOM.nextInt(1_000_000));
            log.info("手机号 {} 获取登录验证码：{}（{} 秒内有效）", phone, code, codeTtlSeconds);
            return new CodeEntry(code, now + codeTtlSeconds * 1000L, now);
        }).code;
    }

    /** 校验验证码，成功后立即删除，防止重复使用 */
    public void verifyCode(String phone, String code) {
        if (phone == null || phone.isEmpty()) {
            throw new BusinessException("手机号不能为空");
        }
        if (code == null || code.isEmpty()) {
            throw new BusinessException("验证码不能为空");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("手机号格式不正确");
        }
        if (!code.matches("^\\d{6}$")) {
            throw new BusinessException("验证码必须是6位数字");
        }

        CodeEntry entry = codes.get(phone);
        if (entry == null) {
            throw new BusinessException("请先获取验证码");
        }
        if (System.currentTimeMillis() > entry.expireAt) {
            codes.remove(phone, entry);
            throw new BusinessException("验证码已过期，请重新获取");
        }
        if (!code.equals(entry.code)) {
            throw new BusinessException("验证码错误");
        }
        codes.remove(phone, entry);
    }

    public long getCodeTtlSeconds() {
        return codeTtlSeconds;
    }

    private void validatePhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new BusinessException("手机号不能为空");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("手机号格式不正确");
        }
    }

    /** 验证码条目：值 + 过期时间戳 + 上次发送时间戳 */
    private static final class CodeEntry {
        private final String code;
        private final long expireAt;
        private final long lastSendAt;

        private CodeEntry(String code, long expireAt, long lastSendAt) {
            this.code = code;
            this.expireAt = expireAt;
            this.lastSendAt = lastSendAt;
        }
    }
}
