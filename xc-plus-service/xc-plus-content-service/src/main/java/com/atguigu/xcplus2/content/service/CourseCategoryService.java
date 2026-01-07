package com.atguigu.xcplus2.content.service;

import com.atguigu.xcplus2.model.entity.content.CourseCategory;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【course_category(课程分类)】的数据库操作Service
 * @createDate 2026-01-06 18:43:30
 */
public interface CourseCategoryService extends IService<CourseCategory> {

    /**
     * 查询课程分类，树状结构
     *
     * @return
     */
    List<CourseCategory> queryCourseCategoryByTree();
}
