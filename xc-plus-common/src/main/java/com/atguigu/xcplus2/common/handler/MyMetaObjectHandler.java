package com.atguigu.xcplus2.common.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 自动填充处理类
 */
@Slf4j
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        log.info("start insert fill ....");
        Date date = new Date();
        this.strictInsertFill(metaObject, "createDate", Date.class, date);
        this.strictInsertFill(metaObject, "changeDate", Date.class, date);
        this.strictInsertFill(metaObject, "finishDate", Date.class, date);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        log.info("start update fill ....");
        Date date = new Date();
        this.setFieldValByName("changeDate", date, metaObject);
        this.setFieldValByName("finishDate", date, metaObject);
    }
}
