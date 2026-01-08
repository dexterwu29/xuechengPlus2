package com.atguigu.xcplus2.content.service;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.model.vo.content.CourseBaseInfoVo;
import com.atguigu.xcplus2.model.dto.content.CourseBaseQueryParams;
import com.atguigu.xcplus2.model.dto.content.CourseBaseSaveDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @author 15858
 * @description 针对表【course_base(课程基本信息)】的数据库操作Service
 * @createDate 2026-01-06 18:43:30
 */
public interface CourseBaseService extends IService<CourseBase> {

    /**
     * 课程分页查询
     *
     * @param pageParams           分页参数
     * @param courseBaseQueryParams 查询条件
     * @return 分页结果
     */
    PageResult<CourseBase> queryCourseBaseList(PageParams pageParams, CourseBaseQueryParams courseBaseQueryParams);

    /**
     * 新增课程
     *
     * @param companyId     机构id
     * @param courseBaseSaveDto 课程信息
     * @return 课程详细信息
     */
    CourseBaseInfoVo createCourseBase(Long companyId, CourseBaseSaveDto courseBaseSaveDto);

    /**
     * 根据id查询课程信息
     *
     * @param courseId 课程id
     * @return 课程详细信息
     */
    CourseBaseInfoVo getCourseBaseInfo(Long courseId);

    /**
     * 修改课程
     *
     * @param companyId     机构id
     * @param courseBaseSaveDto 课程信息
     * @return 课程详细信息
     */
    CourseBaseInfoVo updateCourseBase(Long companyId, CourseBaseSaveDto courseBaseSaveDto);

    /**
     * 删除课程
     *
     * @param companyId 机构id
     * @param courseId  课程id
     */
    void deleteCourseBase(Long companyId, Long courseId);
}
