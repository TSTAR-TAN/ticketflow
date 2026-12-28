package com.ticketflow.common.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * 限流业务标识（如 ticket:create）
     */
    String key();

    /**
     * 时间窗口内允许的最大请求次数
     */
    int max() default 10;

    /**
     * 时间窗口（秒）
     */
    int windowSeconds() default 60;
}
