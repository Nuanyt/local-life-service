package com.sky.annotation;

import com.sky.enumeration.OperationType;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自定义注解,用于识别某个方法需要进行功能字段填充处理
 */
// 指定当前注解的加载位置 为方法
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME) //固定格式
public @interface AutoFill {
    //数据库操作类型：UPDATE INSERT  修改和插入会需要修改公共字段,查询不用
    OperationType value();
}
