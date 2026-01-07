package com.atguigu.xcplus2.system.api;

import com.atguigu.xcplus2.model.entity.system.Dictionary;
import com.atguigu.xcplus2.system.service.DictionaryService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "数据字典接口")
@RestController
public class DictionaryController {

    @Resource
    private DictionaryService dictionaryService;

    @ApiOperation("查询所有数据字典内容")
    @GetMapping("/dictionary/all")
    public List<Dictionary> queryAll() {
        return dictionaryService.queryAll();
    }

    @ApiOperation("根据code查询数据字典")
    @GetMapping("/dictionary/code/{code}")
    public Dictionary getByCode(@PathVariable String code) {
        return dictionaryService.getByCode(code);
    }
}