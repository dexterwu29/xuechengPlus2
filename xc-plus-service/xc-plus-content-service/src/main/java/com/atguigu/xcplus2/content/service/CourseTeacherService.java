package com.atguigu.xcplus2.content.service;

import com.atguigu.xcplus2.model.dto.content.CourseTeacherSaveDto;
import com.atguigu.xcplus2.model.entity.content.CourseTeacher;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【course_teacher(课程-教师关系表)】的数据库操作Service
 * @createDate 2026-01-06 18:43:30
 */
public interface CourseTeacherService extends IService<CourseTeacher> {

    /**
     * 按课程查询教师列表
     */
    List<CourseTeacher> listByCourse(Long courseId);

    /**
     * 新增课程教师（课程未提交状态才允许）
     */
    void createTeacher(CourseTeacherSaveDto dto);

    /**
     * 修改课程教师（课程未提交状态才允许）
     */
    void updateTeacher(CourseTeacherSaveDto dto);

    /**
     * 按课程删除指定教师（课程未提交状态才允许）
     *
     * @param courseId 课程ID
     * @param id       教师记录ID
     */
    void deleteTeacher(Long courseId, Long id);
}
