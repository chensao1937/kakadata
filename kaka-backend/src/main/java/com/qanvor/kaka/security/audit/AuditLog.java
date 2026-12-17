package com.qanvor.kaka.security.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注关键操作，由 {@link AuditLogInterceptor} 在请求完成后写入 t_operation_log。
 * 可在控制器方法上使用；UserContext 由 LoginInterceptor 设置。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    /** 操作类型，例如 LOGIN / REALNAME_AUDIT / PII_QUERY / WITHDRAW_AUDIT / CARD_EXPORT */
    String action();

    /** 操作对象，例如用户 ID、订单号等（静态描述，动态值请由业务侧直接写 OperationLog） */
    String target() default "";

    /** 操作备注 */
    String detail() default "";

    /** 失败请求是否也记录 */
    boolean includeFailure() default false;
}
