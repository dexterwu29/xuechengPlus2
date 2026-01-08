package com.atguigu.xcplus2.content.service.impl;

import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.content.mapper.CourseBaseMapper;
import com.atguigu.xcplus2.content.mapper.CourseTeacherMapper;
import com.atguigu.xcplus2.content.service.CourseTeacherService;
import com.atguigu.xcplus2.model.dto.content.CourseTeacherSaveDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import com.atguigu.xcplus2.model.entity.content.CourseTeacher;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * @author 15858
 * @description 针对表【course_teacher(课程-教师关系表)】的数据库操作Service实现
 * @createDate 2026-01-06 18:43:30
 */
@Service
public class CourseTeacherServiceImpl extends ServiceImpl<CourseTeacherMapper, CourseTeacher>
        implements CourseTeacherService {

    @Resource
    private CourseBaseMapper courseBaseMapper;

    @Override
    public List<CourseTeacher> listByCourse(Long courseId) {
        return this.lambdaQuery()
                .eq(CourseTeacher::getCourseId, courseId)
                .orderByDesc(CourseTeacher::getCreateDate)
                .list();
    }

    @Override
    public void createTeacher(CourseTeacherSaveDto dto) {
        if (dto == null || dto.getCourseId() == null) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_MISSING, "请求体或课程ID不能为空");
        }
        CourseBase courseBase = courseBaseMapper.selectById(dto.getCourseId());
        if (courseBase == null) {
            throw new MyBusinessException(ResultCodeEnum.DATA_NOT_FOUND, "课程不存在");
        }
        if (!"202002".equals(courseBase.getAuditStatus())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程未提交状态下才允许新增教师");
        }
        boolean exists = this.lambdaQuery()
                .eq(CourseTeacher::getCourseId, dto.getCourseId())
                .eq(CourseTeacher::getTeacherName, dto.getTeacherName())
                .count() > 0;
        if (exists) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "该课程已存在该教师");
        }
        CourseTeacher entity = new CourseTeacher();
        BeanUtils.copyProperties(dto, entity);
        boolean saved = this.save(entity);
        if (!saved) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "新增教师失败");
        }
    }

    @Override
    public void updateTeacher(CourseTeacherSaveDto dto) {
        if (dto == null || dto.getId() == null || dto.getCourseId() == null) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_MISSING, "教师ID与课程ID不能为空");
        }
        CourseTeacher exist = this.getById(dto.getId());
        if (exist == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND, "教师记录不存在");
        }
        if (!exist.getCourseId().equals(dto.getCourseId())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "禁止跨课程修改教师");
        }
        CourseBase courseBase = courseBaseMapper.selectById(dto.getCourseId());
        if (courseBase == null || !"202002".equals(courseBase.getAuditStatus())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程未提交状态下才允许修改教师");
        }
        boolean duplicate = this.lambdaQuery()
                .eq(CourseTeacher::getCourseId, dto.getCourseId())
                .eq(CourseTeacher::getTeacherName, dto.getTeacherName())
                .ne(CourseTeacher::getId, dto.getId())
                .count() > 0;
        if (duplicate) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "该课程已存在同名教师");
        }
        BeanUtils.copyProperties(dto, exist);
        boolean ok = this.updateById(exist);
        if (!ok) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "修改教师失败");
        }
    }

    @Override
    public void deleteTeacher(Long courseId, Long id) {
        CourseTeacher exist = this.getById(id);
        if (exist == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND, "教师记录不存在");
        }
        if (!exist.getCourseId().equals(courseId)) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程ID与教师记录不匹配");
        }
        CourseBase courseBase = courseBaseMapper.selectById(courseId);
        if (courseBase == null || !"202002".equals(courseBase.getAuditStatus())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程未提交状态下才允许删除教师");
        }
        boolean ok = this.removeById(id);
        if (!ok) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "删除教师失败");
        }
    }
}



