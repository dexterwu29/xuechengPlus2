package com.atguigu.xcplus2.content.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.content.mapper.*;
import com.atguigu.xcplus2.content.service.CourseBaseService;
import com.atguigu.xcplus2.model.dto.content.CourseBaseQueryParams;
import com.atguigu.xcplus2.model.dto.content.CourseBaseSaveDto;
import com.atguigu.xcplus2.model.entity.content.*;
import com.atguigu.xcplus2.model.vo.content.CourseBaseInfoVo;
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
    private CourseMarketMapper courseMarketMapper;

    @Resource
    private CourseCategoryMapper courseCategoryMapper;

    @Resource
    private TeachplanMapper teachplanMapper;

    @Resource
    private TeachplanMediaMapper teachplanMediaMapper;

    @Resource
    private CourseTeacherMapper courseTeacherMapper;

    @Override
    public PageResult<CourseBase> queryCourseBaseList(PageParams pageParams, CourseBaseQueryParams courseBaseQueryParams) {
        // 构建查询条件
        LambdaQueryWrapper<CourseBase> queryWrapper = new LambdaQueryWrapper<>();

        if (courseBaseQueryParams != null) {
            // 模糊查询课程名称
            queryWrapper.like(StrUtil.isNotBlank(courseBaseQueryParams.getCourseName()), CourseBase::getName, courseBaseQueryParams.getCourseName());
            // 审核状态
            queryWrapper.eq(StrUtil.isNotBlank(courseBaseQueryParams.getAuditStatus()), CourseBase::getAuditStatus, courseBaseQueryParams.getAuditStatus());
            // 发布状态
            queryWrapper.eq(StrUtil.isNotBlank(courseBaseQueryParams.getPublishStatus()), CourseBase::getStatus, courseBaseQueryParams.getPublishStatus());
        }

        // 分页对象
        Page<CourseBase> page = new Page<>(pageParams.getPageNo(), pageParams.getPageSize());
        // 查询
        Page<CourseBase> pageResult = baseMapper.selectPage(page, queryWrapper);

        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageParams.getPageNo(), pageParams.getPageSize());
    }

    @Transactional
    @Override
    public CourseBaseInfoVo createCourseBase(Long companyId, CourseBaseSaveDto courseBaseSaveDto) {
        // 1. 参数校验（必须前置）
        checkCourseMarket(courseBaseSaveDto.getCharge(), courseBaseSaveDto.getPrice());
        // 2. 向课程信息表course_base中添加数据
        CourseBase courseBase = new CourseBase();
        BeanUtils.copyProperties(courseBaseSaveDto, courseBase);
        // 设置默认属性
        courseBase.setCompanyId(companyId);
        courseBase.setCompanyName("MOCK_COMPANY"); // Mock，实际应从机构服务查询
        courseBase.setCreatePeople("1L"); // Mock，实际应从当前登录用户获取
        courseBase.setChangePeople("1L"); // Mock
        courseBase.setAuditStatus("202002"); // 未提交
        courseBase.setStatus("203001"); // 未发布

        int insert = baseMapper.insert(courseBase);
        if (insert <= 0) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR);
        }

        // 3. 向课程营销表course_market中添加数据
        CourseMarket courseMarket = new CourseMarket();
        BeanUtils.copyProperties(courseBaseSaveDto, courseMarket);
        courseMarket.setId(courseBase.getId());
        saveCourseMarket(courseMarket);

        // 4. 返回添加的课程详细信息
        return getCourseBaseInfo(courseBase.getId());
    }

    // 抽取营销参数校验（收费规则/价格等）
    private void checkCourseMarket(String charge, Double price) {
        if (StrUtil.isBlank(charge)) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "收费规则不能为空");
        }
        if ("201001".equals(charge)) { // 收费
            if (price == null || price <= 0) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "收费课程价格必须大于0");
            }
        }
    }

    @Override
    public CourseBaseInfoVo getCourseBaseInfo(Long courseId) {
        // 1. 查询课程基本信息
        CourseBase courseBase = baseMapper.selectById(courseId);
        if (courseBase == null) {
            return null;
        }

        // 2. 查询课程营销信息
        CourseMarket courseMarket = courseMarketMapper.selectById(courseId);

        // 3. 组装结果
        CourseBaseInfoVo courseBaseInfoVo = new CourseBaseInfoVo();
        BeanUtils.copyProperties(courseBase, courseBaseInfoVo);
        if (courseMarket != null) {
            BeanUtils.copyProperties(courseMarket, courseBaseInfoVo);
        }

        // 4. 查询分类名称（大分类、小分类）
        // 4.1 查询大分类
        CourseCategory mtCategory = courseCategoryMapper.selectById(courseBase.getMt());
        if (mtCategory != null) {
            courseBaseInfoVo.setMtName(mtCategory.getName());
        }
        // 4.2 查询小分类
        CourseCategory stCategory = courseCategoryMapper.selectById(courseBase.getSt());
        if (stCategory != null) {
            courseBaseInfoVo.setStName(stCategory.getName());
        }

        return courseBaseInfoVo;
    }

    @Transactional
    @Override
    public CourseBaseInfoVo updateCourseBase(Long companyId, CourseBaseSaveDto courseBaseSaveDto) {
        Long courseId = courseBaseSaveDto.getId();
        // 1. 参数校验（必须前置）
        checkCourseMarket(courseBaseSaveDto.getCharge(), courseBaseSaveDto.getPrice());
        // 2. 业务校验
        CourseBase courseBase = baseMapper.selectById(courseId);
        if (courseBase == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND); // 使用自定义枚举
        }
        if (!courseBase.getCompanyId().equals(companyId)) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED); // 本机构只能修改本机构的课程
        }

        // 3. 更新课程基本信息
        BeanUtils.copyProperties(courseBaseSaveDto, courseBase);
        courseBase.setChangePeople("2L"); // Mock
        baseMapper.updateById(courseBase);

        // 4. 更新课程营销信息
        CourseMarket courseMarket = new CourseMarket();
        BeanUtils.copyProperties(courseBaseSaveDto, courseMarket);
        courseMarket.setId(courseId);
        saveCourseMarket(courseMarket);

        // 5. 返回更新后的详细信息
        return getCourseBaseInfo(courseId);
    }

    // 保存营销信息逻辑
    private void saveCourseMarket(CourseMarket courseMarket) {
        // Check if exists
        CourseMarket courseMarketObj = courseMarketMapper.selectById(courseMarket.getId());
        if (courseMarketObj == null) {
            // Insert
            int n = courseMarketMapper.insert(courseMarket);
            if (n <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR);
            }
        } else {
            // Update
            BeanUtils.copyProperties(courseMarket, courseMarketObj);
            courseMarketObj.setId(courseMarket.getId());
            int n = courseMarketMapper.updateById(courseMarketObj);
            if (n <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR);
            }
        }
    }

    @Transactional
    @Override
    public void deleteCourse(Long courseId) {
        // 1. 获取课程信息
        CourseBase courseBase = baseMapper.selectById(courseId);
        if (courseBase == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND);
        }
        // 硬编码鉴权：仅允许指定机构执行删除
        Long operatorCompanyId = 1232141425L;
        if (!operatorCompanyId.equals(courseBase.getCompanyId())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "没有删除权限");
        }
        // 2. 仅未提交状态允许删除整课
        if (!"202002".equals(courseBase.getAuditStatus())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程未提交状态方可删除");
        }
        // 3.1 删除课程计划媒资（按courseId）
        teachplanMediaMapper.delete(new LambdaQueryWrapper<TeachplanMedia>()
                .eq(TeachplanMedia::getCourseId, courseId));
        // 3.2 删除课程计划（按courseId）
        teachplanMapper.delete(new LambdaQueryWrapper<Teachplan>()
                .eq(Teachplan::getCourseId, courseId));
        // 3.3 删除课程教师（按courseId）
        courseTeacherMapper.delete(new LambdaQueryWrapper<CourseTeacher>()
                .eq(CourseTeacher::getCourseId, courseId));
        // 3.4 删除营销
        courseMarketMapper.deleteById(courseId);
        // 3.5 删除基本信息
        baseMapper.deleteById(courseId);
    }
}

