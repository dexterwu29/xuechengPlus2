package com.atguigu.xcplus2.content.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.content.mapper.CourseBaseMapper;
import com.atguigu.xcplus2.content.service.CourseBaseService;
import com.atguigu.xcplus2.model.dto.content.AddCourseDto;
import com.atguigu.xcplus2.model.dto.content.QueryCourseParamsDto;
import com.atguigu.xcplus2.model.dto.content.UpdateCourseDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;

/**
 * @author 15858
 * @description 针对表【course_base(课程基本信息)】的数据库操作Service实现
 * @createDate 2026-01-06 18:43:30
 */
@Service
public class CourseBaseServiceImpl extends ServiceImpl<CourseBaseMapper, CourseBase>
        implements CourseBaseService {

    @Resource
    private CourseBaseMapper courseBaseMapper;

    @Override
    public PageResult<CourseBase> queryCourseBaseList(PageParams pageParams, QueryCourseParamsDto queryCourseParamsDto) {
        // 构建查询条件
        LambdaQueryWrapper<CourseBase> queryWrapper = new LambdaQueryWrapper<>();

        if (queryCourseParamsDto != null) {
            // 模糊查询课程名称
            queryWrapper.like(StrUtil.isNotBlank(queryCourseParamsDto.getCourseName()), CourseBase::getName, queryCourseParamsDto.getCourseName());
            // 审核状态
            queryWrapper.eq(StrUtil.isNotBlank(queryCourseParamsDto.getAuditStatus()), CourseBase::getAuditStatus, queryCourseParamsDto.getAuditStatus());
            // 发布状态
            queryWrapper.eq(StrUtil.isNotBlank(queryCourseParamsDto.getPublishStatus()), CourseBase::getStatus, queryCourseParamsDto.getPublishStatus());
        }

        // 分页对象
        Page<CourseBase> page = new Page<>(pageParams.getPageNo(), pageParams.getPageSize());
        // 查询
        Page<CourseBase> pageResult = courseBaseMapper.selectPage(page, queryWrapper);

        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageParams.getPageNo(), pageParams.getPageSize());
    }

    @Transactional
    @Override
    public CourseBase createCourseBase(Long companyId, AddCourseDto addCourseDto) {
        // 新增对象
        CourseBase courseBase = new CourseBase();
        BeanUtils.copyProperties(addCourseDto, courseBase);
        // 设置默认属性
        courseBase.setCompanyId(companyId);
        courseBase.setCompanyName("MOCK_COMPANY"); // Mock
        courseBase.setCreatePeople("1L"); // Mock
        courseBase.setChangePeople("1L"); // Mock
        courseBase.setAuditStatus("202002"); // 未提交
        courseBase.setStatus("203001"); // 未发布

        // 插入课程基本信息
        int insert = courseBaseMapper.insert(courseBase);
        if (insert <= 0) {
            throw new RuntimeException("添加课程失败");
        }

        // 返回添加的课程信息
        return getCourseBaseInfo(courseBase.getId());
    }

    @Override
    public CourseBase getCourseBaseInfo(Long courseId) {
        return courseBaseMapper.selectById(courseId);
    }

    @Transactional
    @Override
    public CourseBase updateCourseBase(Long companyId, UpdateCourseDto updateCourseDto) {
        Long courseId = updateCourseDto.getId();
        CourseBase courseBase = courseBaseMapper.selectById(courseId);
        if (courseBase == null) {
            throw new RuntimeException("课程不存在");
        }
        if (!courseBase.getCompanyId().equals(companyId)) {
            throw new RuntimeException("本机构只能修改本机构的课程");
        }

        BeanUtils.copyProperties(updateCourseDto, courseBase);
        courseBase.setChangePeople("1L"); // Mock

        // Update Base
        courseBaseMapper.updateById(courseBase);

        return getCourseBaseInfo(courseId);
    }

    @Transactional
    @Override
    public void deleteCourseBase(Long companyId, Long courseId) {
        CourseBase courseBase = courseBaseMapper.selectById(courseId);
        if (courseBase == null) {
            throw new RuntimeException("课程不存在");
        }
        if (!companyId.equals(courseBase.getCompanyId())) {
            throw new RuntimeException("只能删除本机构的课程");
        }
        // Delete Base
        courseBaseMapper.deleteById(courseId);
    }
}

