package com.campushub.common.annotation;

import java.lang.annotation.*;

/**
 * 操作审计注解：标注在 Controller 方法上，由 AuditLogAspect 自动写入 operation_log
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {
    /** 所属模块 */
    String module() default "";

    /** 操作描述 */
    String action() default "";
}