package com.qiyebao.auction.common;

/**
 * 业务异常
 * <p>
 * 统一由 {@link GlobalExceptionHandler} 拦截并转换为 {@link Result#error(int, String)}。
 * 所有业务逻辑需要中断并返回错误码时抛出此异常。
 */
public class BusinessException extends RuntimeException {

    /** 错误码（参见错误码体系：1xxx参数、2xxx业务、3xxx权限、5xxx系统） */
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
