package com.movie.enums;

import lombok.Getter;

/**
 * 统一响应状态码枚举
 * 与前端 Axios 响应拦截器约定：code == 200 成功，401 登录失效，403 无权限
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "success"),
    BAD_REQUEST(400, "请求参数错误"),
    VALIDATION_ERROR(400, "参数校验失败"),
    UNAUTHORIZED(401, "登录已失效，请重新登录"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方式不支持"),
    CONFLICT(409, "资源冲突"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    BUSINESS_ERROR(500, "业务处理失败"),
    SYSTEM_ERROR(500, "服务器内部错误"),

    // 业务相关错误码
    USERNAME_EXISTS(40901, "用户名已存在"),
    PHONE_EXISTS(40902, "手机号已注册"),
    PASSWORD_ERROR(40001, "用户名或密码错误"),
    USER_DISABLED(40301, "账号已被禁用"),
    SEAT_NOT_AVAILABLE(40903, "座位已被锁定或售出，请重新选座"),
    SCHEDULE_NOT_SELLABLE(40904, "场次已开场或不可售票"),
    ORDER_EXPIRED(40905, "订单已超时关闭"),
    REFUND_NOT_ALLOWED(40906, "当前时间不允许退票"),
    PAYMENT_ALREADY_DONE(40907, "订单已完成支付，请勿重复支付");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
