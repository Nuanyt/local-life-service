package com.sky.handler;

import com.sky.constant.MessageConstant;
import com.sky.exception.BaseException;
import com.sky.exception.RateLimitException;
import com.sky.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.sql.SQLIntegrityConstraintViolationException;

/**
 * 全局异常处理器，处理项目中抛出的业务异常
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 捕获业务异常
     * @param ex
     * @return
     */
    @ExceptionHandler
    public Result exceptionHandler(BaseException ex){
        log.error("异常信息：{}", ex.getMessage());
        return Result.error(ex.getMessage());
    }

    /**
     * 接口限流
     * <p>
     * 限流是「预期内的保护行为」，不是系统故障，所以记 warn 而不是 error ——
     * 否则一被刷就刷满 error 日志，真正的问题反而被淹掉。
     * 响应用的还是统一的失败结构，前端照常提示 msg 即可
     */
    @ExceptionHandler
    public Result exceptionHandler(RateLimitException ex){
        log.warn("请求被限流：{}", ex.getMessage());
        return Result.error(ex.getMessage());
    }

    /**
     * 上传的文件超过大小限制
     * <p>
     * 这个是容器层抛出来的，比业务代码里的 size 校验更早触发，
     * 不单独接住的话用户看到的就是一个 500
     */
    @ExceptionHandler
    public Result exceptionHandler(MaxUploadSizeExceededException ex){
        log.error("上传文件超过大小限制：{}", ex.getMessage());
        return Result.error(MessageConstant.UPLOAD_IMAGE_TOO_LARGE);
    }

    /**
     * 处理SQL异常
     * @param ex
     * @return
     */
    @ExceptionHandler
    public Result exceptionHandler(SQLIntegrityConstraintViolationException ex){
        //Duplicate entry '小智' for key 'employee.idx_username'
        String message = ex.getMessage();
        if(message.contains("Duplicate entry")){
            String[] split = message.split(" ");
            String username = split[2];
            String msg = username + MessageConstant.ALREADY_EXIST;
            return Result.error(msg);
        }else{//提示信息用常量规范起来
            return Result.error(MessageConstant.UNKNOWN_ERROR);
        }
    }

}
