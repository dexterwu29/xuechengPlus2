package com.atguigu.xcplus2.system.service.impl;

import com.atguigu.xcplus2.model.entity.system.Dictionary;
import com.atguigu.xcplus2.system.mapper.DictionaryMapper;
import com.atguigu.xcplus2.system.service.DictionaryService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【dictionary(数据字典)】的数据库操作Service实现
 * @createDate 2026-01-07 10:43:34
 */
@Service
public class DictionaryServiceImpl extends ServiceImpl<DictionaryMapper, Dictionary>
        implements DictionaryService {

    @Override
    public List<Dictionary> queryAll() {
        return this.list();
    }

    @Override
    public Dictionary getByCode(String code) {
        // 根据code查询数据字典
        return this.getOne(new LambdaQueryWrapper<Dictionary>().eq(Dictionary::getCode, code));
    }
}




