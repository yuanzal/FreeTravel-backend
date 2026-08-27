package com.freetravel.common.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    OK(0, "ok"),
    BAD_REQUEST(40000, "请求参数错误"),
    PLAN_DESTINATION_TOO_BROAD(40001, "请选择具体城市或一级行政区"),
    UNAUTHORIZED(40100, "未登录或令牌无效"),
    FORBIDDEN(40300, "无权限"),
    NOT_FOUND(40400, "资源不存在"),
    CONFLICT(40900, "版本冲突"),
    RATE_LIMITED(42900, "请求过于频繁"),
    AGENT_FAILED(50010, "行程规划失败"),
    AGENT_DEGRADED(50011, "行程规划降级"),
    INTERNAL(50000, "系统繁忙");

    private final int code;
    private final String message;
}
