package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.model.dto.content.QueryCourseParamsDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CourseBaseInfoController {

    //    @ApiOperation("课程查询接口")
    @PostMapping("/course/list")
    public PageResult<CourseBase> getCoursePage(PageParams pageParams, @RequestBody QueryCourseParamsDto queryCourseParams) {

        return null;

    }
}