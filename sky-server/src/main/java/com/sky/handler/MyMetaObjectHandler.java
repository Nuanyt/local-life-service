package com.sky.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.sky.context.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 公共字段自动填充处理器
 *
 * 说明：项目原有 AutoFillAspect 通过 AOP 拦截带 @AutoFill 注解的 Mapper 方法实现填充，
 * 该方式无法作用于 MyBatis-Plus BaseMapper 提供的原生方法（insert / updateById 等），
 * 因此此处实现 MP 的 MetaObjectHandler，由 MP 在 SQL 参数组装阶段完成填充。
 *
 * 填充策略与 AutoFillAspect 保持一致：createTime / createUser 在新增时填充，
 * updateTime / updateUser 在新增与修改时均强制刷新。
 */
@Component
@Slf4j
public class MyMetaObjectHandler implements MetaObjectHandler {

    private static final String FIELD_CREATE_TIME = "createTime";
    private static final String FIELD_UPDATE_TIME = "updateTime";
    private static final String FIELD_CREATE_USER = "createUser";
    private static final String FIELD_UPDATE_USER = "updateUser";

    /**
     * 新增时填充
     *
     * @param metaObject
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        log.info("MyBatis-Plus 公共字段自动填充[insert]...");
        LocalDateTime now = LocalDateTime.now();
        Long currentId = BaseContext.getCurrentId();

        // 使用强制赋值而非 strictInsertFill，保证与原有 AutoFillAspect 行为一致
        setFieldValueIfPresent(metaObject, FIELD_CREATE_TIME, now);
        setFieldValueIfPresent(metaObject, FIELD_CREATE_USER, currentId);
        setFieldValueIfPresent(metaObject, FIELD_UPDATE_TIME, now);
        setFieldValueIfPresent(metaObject, FIELD_UPDATE_USER, currentId);
    }

    /**
     * 修改时填充
     *
     * @param metaObject
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        log.info("MyBatis-Plus 公共字段自动填充[update]...");
        LocalDateTime now = LocalDateTime.now();
        Long currentId = BaseContext.getCurrentId();

        // 修改时同样强制刷新，避免沿用数据库中查出的旧值
        setFieldValueIfPresent(metaObject, FIELD_UPDATE_TIME, now);
        setFieldValueIfPresent(metaObject, FIELD_UPDATE_USER, currentId);
    }

    /**
     * 实体存在该属性时才赋值，避免对无公共字段的实体（如 Orders）报错
     *
     * @param metaObject
     * @param fieldName
     * @param fieldVal
     */
    private void setFieldValueIfPresent(MetaObject metaObject, String fieldName, Object fieldVal) {
        if (metaObject.hasSetter(fieldName)) {
            metaObject.setValue(fieldName, fieldVal);
        }
    }
}
