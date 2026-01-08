package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.content.service.CourseTeacherService;
import com.atguigu.xcplus2.model.dto.content.CourseTeacherSaveDto;
import com.atguigu.xcplus2.model.entity.content.CourseTeacher;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "师资管理接口")
@RestController
public class CourseTeacherController {

    @Resource
    private CourseTeacherService courseTeacherService;

    @ApiOperation("按课程查询教师列表")
    @GetMapping("/courseTeacher/list/{courseId}")
    public List<CourseTeacher> listByCourse(@PathVariable Long courseId) {
        return courseTeacherService.listByCourse(courseId);
    }

    @ApiOperation("新增课程教师")
    @PostMapping("/courseTeacher")
    public void create(@RequestBody @Validated CourseTeacherSaveDto dto) {
        courseTeacherService.createTeacher(dto);
    }

    @ApiOperation("修改课程教师")
    @PutMapping("/courseTeacher")
    public void update(@RequestBody @Validated CourseTeacherSaveDto dto) {
        courseTeacherService.updateTeacher(dto);
    }

    @ApiOperation("按课程删除指定教师")
    @DeleteMapping("/courseTeacher/course/{courseId}/{id}")
    public void deleteByCourse(@PathVariable Long courseId, @PathVariable Long id) {
        courseTeacherService.deleteTeacher(courseId, id);
    }
}
