package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.content.service.TeachplanService;
import com.atguigu.xcplus2.model.dto.content.TeachplanTreeDto;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "课程教学计划接口")
@RestController
public class TeachplanController {

    @Resource
    private TeachplanService teachplanService;

    @ApiOperation("查询课程教学计划by树状结构")
    @GetMapping("/teachplan/{courseId}/tree-nodes")
    public List<TeachplanTreeDto> getTreeNodes(@PathVariable Long courseId) {
        return teachplanService.queryTeachplanByTree(courseId);
    }
}

