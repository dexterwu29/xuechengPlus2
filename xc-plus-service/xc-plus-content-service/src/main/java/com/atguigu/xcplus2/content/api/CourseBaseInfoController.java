package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.content.service.CourseBaseService;
import com.atguigu.xcplus2.model.dto.content.AddCourseDto;
import com.atguigu.xcplus2.model.dto.content.QueryCourseParamsDto;
import com.atguigu.xcplus2.model.dto.content.UpdateCourseDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@Api(tags = "课程信息管理接口")
@RestController
public class CourseBaseInfoController {

    @Resource
    private CourseBaseService courseBaseService;

    @ApiOperation("课程查询接口")
    @PostMapping("/course/list")
    public PageResult<CourseBase> getCoursePage(PageParams pageParams, @RequestBody(required = false) QueryCourseParamsDto queryCourseParams) {
        return courseBaseService.queryCourseBaseList(pageParams, queryCourseParams);
    }

    @ApiOperation("新增课程")
    @PostMapping("/course")
    public CourseBase createCourseBase(@RequestBody @Validated AddCourseDto addCourseDto) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        return courseBaseService.createCourseBase(companyId, addCourseDto);
    }

    @ApiOperation("根据课程id查询课程基础信息")
    @GetMapping("/course/{courseId}")
    public CourseBase getCourseBaseById(@PathVariable Long courseId) {
        return courseBaseService.getCourseBaseInfo(courseId);
    }

    @ApiOperation("修改课程基础信息")
    @PutMapping("/course")
    public CourseBase updateCourseBase(@RequestBody @Validated UpdateCourseDto updateCourseDto) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        return courseBaseService.updateCourseBase(companyId, updateCourseDto);
    }

    @ApiOperation("删除课程")
    @DeleteMapping("/course/{courseId}")
    public void deleteCourseBase(@PathVariable Long courseId) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        courseBaseService.deleteCourseBase(companyId, courseId);
    }
}
