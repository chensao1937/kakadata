package com.qanvor.kaka.modules.auth.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 中国居民身份证号格式与校验位校验（允许为空，必填由 @NotBlank 控制）。 */
@Documented
@Constraint(validatedBy = ChinaIdCardValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ChinaIdCard {

    String message() default "身份证号格式或校验位不正确";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
