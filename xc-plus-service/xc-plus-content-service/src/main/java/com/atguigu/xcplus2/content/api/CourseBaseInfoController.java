package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.common.validation.ValidationGroups;
import com.atguigu.xcplus2.content.service.CourseBaseService;
import com.atguigu.xcplus2.model.vo.content.CourseBaseInfoVo;
import com.atguigu.xcplus2.model.dto.content.CourseBaseQueryParams;
import com.atguigu.xcplus2.model.dto.content.CourseBaseSaveDto;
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

    @ApiOperation("查询课程by分页条件")
    @PostMapping("/course/list")
    public PageResult<CourseBase> getCoursePage(PageParams pageParams, @RequestBody(required = false) CourseBaseQueryParams queryCourseParams) {
        return courseBaseService.queryCourseBaseList(pageParams, queryCourseParams);
    }

    @ApiOperation("新增课程")
    @PostMapping("/course")
    public CourseBaseInfoVo createCourseBase(@RequestBody @Validated(ValidationGroups.Insert.class) CourseBaseSaveDto courseBaseSaveDto) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        return courseBaseService.createCourseBase(companyId, courseBaseSaveDto);
    }

    @ApiOperation("查询课程by根据id")
    @GetMapping("/course/{courseId}")
    public CourseBaseInfoVo getCourseBaseById(@PathVariable Long courseId) {
        return courseBaseService.getCourseBaseInfo(courseId);
    }

    @ApiOperation("修改课程")
    @PutMapping("/course")
    public CourseBaseInfoVo updateCourseBase(@RequestBody @Validated(ValidationGroups.Update.class) CourseBaseSaveDto courseBaseSaveDto) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        return courseBaseService.updateCourseBase(companyId, courseBaseSaveDto);
    }

    @ApiOperation("删除课程")
    @DeleteMapping("/course/{courseId}")
    public void deleteCourseBase(@PathVariable Long courseId) {
        // 机构id，由于认证系统没有上线暂时硬编码
        Long companyId = 1232141425L;
        courseBaseService.deleteCourseBase(companyId, courseId);
    }
}
