package com.campushub.common.exception;

import com.campushub.common.result.Result;
import com.campushub.common.result.ResultCode;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器
 * <p>
 * 目标：任何异常都返回统一结构 {@code {code, message, data}}，
 * 前端只需判断 code，不用面对 Spring 默认的 Whitelabel 错误页或 HTML 堆栈。
 *
 * @author campushub
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常（用户可读的规则提示，例如"活动人数已满"）
     * 这类异常是正常业务分支，用 warn 记录即可，不需要 ERROR 堆栈刷屏。
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * RequestBody 参数校验异常（DTO 上有 @Valid + 校验注解）
     * 取第一条校验失败信息返回，避免一次给前端塞十几条提示。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = fieldError != null ? fieldError.getDefaultMessage() : "参数校验失败";
        log.warn("参数校验异常: {}", message);
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 表单/查询参数绑定异常
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = fieldError != null ? fieldError.getDefaultMessage() : "参数绑定失败";
        log.warn("参数绑定异常: {}", message);
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 方法参数上的约束校验失败（Controller 类加 @Validated 后，@RequestParam 上的 @Min/@Max 才会生效）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolationException(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getMessage())
                .orElse("参数校验失败");
        log.warn("参数约束校验异常: {}", message);
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 请求体 JSON 解析失败：字段类型不对、日期格式不对、JSON 语法错误等
     * 典型场景：前端把 "2026-11-20" 传给 LocalDateTime 字段。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return Result.fail(ResultCode.PARAM_ERROR.getCode(),
                "请求参数格式错误，请检查字段类型与日期格式（yyyy-MM-dd HH:mm:ss）");
    }

    /**
     * 缺少必填的查询参数，例如 /activity?page=1 但业务要求必须带 keyword
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParameter(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), "缺少必填参数：" + e.getParameterName());
    }

    /**
     * 参数类型不匹配，例如 /activity/abc（期望 Long 却给了字符串）
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配: name={}, value={}", e.getName(), e.getValue());
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), "参数 " + e.getName() + " 类型不正确");
    }

    /**
     * 唯一键冲突（并发重复提交：重复报名、重复入队、重复预约等）
     * 数据库约束兜底触发，转成用户可读的 400，而不是 5000 系统错误
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一键冲突: {}", e.getMessage());
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), "请勿重复提交（数据已存在）");
    }

    /**
     * 请求方法不支持，例如对只接受 POST 的接口发了 GET
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMethod());
        return Result.fail(ResultCode.METHOD_NOT_ALLOWED.getCode(), "请求方法不支持：" + e.getMethod());
    }

    /**
     * 静态资源 / 接口路径不存在（Spring 6.1 起由 NoResourceFoundException 表示 404）
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e) {
        log.warn("请求路径不存在: {}", e.getResourcePath());
        return Result.fail(ResultCode.NOT_FOUND.getCode(), "请求的资源不存在");
    }

    /**
     * 上传文件超过大小限制（yml 中 spring.servlet.multipart.max-file-size）
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("上传文件过大: {}", e.getMessage());
        return Result.fail(ResultCode.PARAM_ERROR.getCode(), "上传文件过大，请压缩后再试");
    }

    /**
     * 兜底：未被上面任何分支捕获的异常
     * 只把真实异常打到服务端日志，返回给前端的永远是统一提示，避免泄露堆栈/表结构。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常: {}", e.getMessage(), e);
        return Result.fail(ResultCode.SYSTEM_ERROR);
    }

}
