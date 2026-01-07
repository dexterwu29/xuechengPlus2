package com.atguigu.xcplus2.system.service;

import com.atguigu.xcplus2.model.entity.system.Dictionary;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【dictionary(数据字典)】的数据库操作Service
 * @createDate 2026-01-07 10:43:34
 */
public interface DictionaryService extends IService<Dictionary> {
    /**
     * 查询所有数据字典内容
     *
     * @return
     */
    List<Dictionary> queryAll();

    /**
     * 根据code查询数据字典
     *
     * @param code -- String 数据字典Code
     * @return
     */
    Dictionary getByCode(String code);
}
