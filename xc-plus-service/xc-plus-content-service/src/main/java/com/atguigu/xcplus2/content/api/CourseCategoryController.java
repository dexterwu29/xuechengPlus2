package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.content.service.CourseCategoryService;
import com.atguigu.xcplus2.model.entity.content.CourseCategory;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "课程分类接口")
@RestController
public class CourseCategoryController {

    @Resource
    private CourseCategoryService courseCategoryService;

    @ApiOperation("查询课程分类by树状结构")
    @GetMapping("/course-category/tree-nodes")
    public List<CourseCategory> getTreeNodes() {
        return courseCategoryService.queryCourseCategoryByTree();
    }
}
