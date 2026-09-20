package com.sky.exception;

/**
 * 重复提交异常
 * <p>
 * 单独建一个类是为了让幂等切面能识别出来：重复提交不算「业务失败」，
 * 不该把已经消耗掉的 token 还回去；而购物车为空这类真正的业务失败才需要还
 */
public class RepeatSubmitException extends BaseException {

    public RepeatSubmitException(String msg) {
        super(msg);
    }

}
