package com.zhixing.smartlearning.exception;

/**
 * 数据库唯一约束冲突（用户名 / 邮箱重复）的内部信号，用于在并发注册时映射为 409。
 */
public class DuplicateKeyException extends RuntimeException {

    public DuplicateKeyException(Throwable cause) {
        super(cause);
    }
}
