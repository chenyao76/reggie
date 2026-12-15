package com.itheima.reggie.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 全局异常处理：把各类异常统一翻译成 {@link Result}，接口不再自行处理错误。
 *
 * <p>映射规则：</p>
 * <ul>
 *     <li>{@code @NotBlank / @NotNull / @NotEmpty} 校验失败、请求体或参数缺失 → 400</li>
 *     <li>{@code @Pattern / @Size} 等格式校验失败、业务异常、唯一键冲突 → 4001</li>
 *     <li>其他未知异常 → 4001，日志保留堆栈便于排查</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：Service 抛什么 code 就返回什么 code */
    @ExceptionHandler(BusinessException.class)
    public Result<String> handleBusinessException(BusinessException ex) {
        log.warn("业务异常：{}", ex.getMessage());
        return Result.error(ex.getCode(), ex.getMessage());
    }

    /** @Valid 校验请求体失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        return handleObjectErrors(ex.getBindingResult().getAllErrors());
    }

    /** 表单 / 查询参数绑定校验失败 */
    @ExceptionHandler(BindException.class)
    public Result<String> handleBindException(BindException ex) {
        return handleObjectErrors(ex.getBindingResult().getAllErrors());
    }

    /** @Validated 校验方法参数失败 */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<String> handleConstraintViolationException(ConstraintViolationException ex) {
        List<String> messages = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toList());
        boolean hasEmptyParam = ex.getConstraintViolations().stream()
                .anyMatch(v -> isEmptyConstraint(v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName()));
        return Result.error(codeOf(hasEmptyParam), join(messages));
    }

    /** 请求体缺失（400）或 JSON 格式错误（4001） */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<String> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        String message = String.valueOf(ex.getMessage());
        boolean missingBody = message.contains("Required request body is missing");
        return Result.error(codeOf(missingBody), missingBody ? "请求参数不能为空" : "请求参数格式不正确");
    }

    /** URL 上的必填参数缺失 → 400 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<String> handleMissingServletRequestParameterException(MissingServletRequestParameterException ex) {
        return Result.paramError(ex.getParameterName() + "不能为空");
    }

    /** 参数类型不匹配，例如 age=abc → 4001 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<String> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        return Result.error(ex.getName() + "格式不正确");
    }

    /** 数据库唯一键冲突 → 4001 */
    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    public Result<String> handleSqlIntegrityConstraintViolationException(SQLIntegrityConstraintViolationException ex) {
        String message = ex.getMessage();
        if (message != null && message.contains("Duplicate entry")) {
            String[] parts = message.split(" ");
            String duplicated = parts.length > 2 ? parts[2].replace("'", "") : "数据";
            return Result.error(duplicated + "已存在");
        }
        log.error("数据库完整性异常", ex);
        return Result.error("数据写入失败，请稍后再试");
    }

    /** MyBatis 等框架包装后的完整性冲突 → 4001 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<String> handleDataIntegrityViolationException(DataIntegrityViolationException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof SQLIntegrityConstraintViolationException) {
                return handleSqlIntegrityConstraintViolationException((SQLIntegrityConstraintViolationException) cause);
            }
            cause = cause.getCause();
        }
        log.error("数据完整性异常", ex);
        return Result.error("数据写入失败，请稍后再试");
    }

    /** 系统兜底异常 → 4001 */
    @ExceptionHandler(Exception.class)
    public Result<String> handleException(Exception ex) {
        log.error("系统异常", ex);
        return Result.error("系统繁忙，请稍后再试");
    }

    /**
     * 根据校验注解区分：必填注解缺失返回 400，其余（格式类）返回 4001。
     * FieldError#getCodes() 形如 [NotBlank.userLoginRequest.phone, ...]。
     */
    private Result<String> handleObjectErrors(List<ObjectError> errors) {
        List<String> messages = errors.stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.toList());
        boolean hasEmptyParam = errors.stream()
                .anyMatch(error -> error.getCodes() != null
                        && java.util.Arrays.stream(error.getCodes())
                        .anyMatch(this::isEmptyConstraint));
        return Result.error(codeOf(hasEmptyParam), join(messages));
    }

    private boolean isEmptyConstraint(String code) {
        return code.contains("NotBlank") || code.contains("NotNull") || code.contains("NotEmpty");
    }

    private Integer codeOf(boolean paramEmpty) {
        return paramEmpty ? ResultCode.PARAM_EMPTY.getCode() : ResultCode.BUSINESS_ERROR.getCode();
    }

    private String join(List<String> messages) {
        return messages.stream().distinct().collect(Collectors.joining("；"));
    }
}
