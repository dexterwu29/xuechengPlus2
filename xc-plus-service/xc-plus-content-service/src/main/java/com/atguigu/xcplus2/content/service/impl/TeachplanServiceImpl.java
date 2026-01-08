package com.atguigu.xcplus2.content.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.content.mapper.TeachplanMapper;
import com.atguigu.xcplus2.content.mapper.TeachplanMediaMapper;
import com.atguigu.xcplus2.content.service.TeachplanService;
import com.atguigu.xcplus2.model.dto.content.TeachplanSaveDto;
import com.atguigu.xcplus2.model.entity.content.Teachplan;
import com.atguigu.xcplus2.model.entity.content.TeachplanMedia;
import com.atguigu.xcplus2.model.vo.content.TeachplanTreeVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 15858
 * @description 针对表【teachplan(课程计划)】的数据库操作Service实现
 * @createDate 2026-01-06 18:43:30
 */
@Service
public class TeachplanServiceImpl extends ServiceImpl<TeachplanMapper, Teachplan>
        implements TeachplanService {

    @Resource
    private TeachplanMediaMapper teachplanMediaMapper;

    /**
     * 查询课程教学计划，树形结构
     *
     * @param courseId 课程ID
     * @return
     */
    @Override
    public java.util.List<TeachplanTreeVo> queryTeachplanTreeByTree(Long courseId) {
        if (courseId == null || courseId <= 0) {
            return Collections.emptyList();
        }
        // 1. 查询所有计划
        List<Teachplan> plans = this.lambdaQuery().eq(Teachplan::getCourseId, courseId).list();
        if (plans == null || plans.isEmpty()) {
            return Collections.emptyList();
        }
        // 2. 构建树形结构
        Set<Long> planIds = plans.stream().map(Teachplan::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<TeachplanMedia> medias = planIds.isEmpty() ? Collections.emptyList()
                : teachplanMediaMapper.selectList(new LambdaQueryWrapper<TeachplanMedia>()
                .in(TeachplanMedia::getTeachplanId, planIds));
        Map<Long, TeachplanMedia> mediaMap;
        if (medias == null || medias.isEmpty()) {
            mediaMap = Collections.emptyMap();
        } else {
            mediaMap = medias.stream().filter(m -> m.getTeachplanId() != null)
                    .collect(Collectors.toMap(TeachplanMedia::getTeachplanId, m -> m, (a, b) -> a));
        }
        Map<Long, TeachplanTreeVo> index = new HashMap<>();
        List<TeachplanTreeVo> roots = new ArrayList<>();
        for (Teachplan p : plans) {
            TeachplanTreeVo dto = new TeachplanTreeVo();
            BeanUtils.copyProperties(p, dto);
            dto.setTeachPlanTreeNodes(new ArrayList<>());
            TeachplanMedia m = mediaMap.get(p.getId());
            if (m != null) {
                dto.setTeachplanMedia(m);
            }
            index.put(p.getId(), dto);
        }
        for (Teachplan p : plans) {
            TeachplanTreeVo dto = index.get(p.getId());
            Long parentId = p.getParentid();
            if (parentId == null || parentId == 0) {
                roots.add(dto);
            } else {
                TeachplanTreeVo parent = index.get(parentId);
                if (parent != null) {
                    parent.getTeachPlanTreeNodes().add(dto);
                } else {
                    roots.add(dto);
                }
            }
        }
        sort(roots);
        return roots;
    }

    /**
     * 课程计划排序
     *
     * @param nodes
     */
    private void sort(List<TeachplanTreeVo> nodes) {
        if (nodes == null || nodes.isEmpty()) return;
        nodes.sort((a, b) -> {
            int sa = (a.getOrderby() == null) ? 0 : a.getOrderby();
            int sb = (b.getOrderby() == null) ? 0 : b.getOrderby();
            return Integer.compare(sa, sb);
        });
        for (TeachplanTreeVo n : nodes) {
            sort(n.getTeachPlanTreeNodes());
        }
    }

    /**
     * 保存课程计划
     *
     * @param dto 保存请求
     */
    @Override
    public void saveTeachplan(TeachplanSaveDto dto) {
        // 参数校验
        if (dto == null) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_MISSING, "请求体不能为空");
        }
        if (dto.getCourseId() == null || dto.getCourseId() <= 0) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "课程ID不合法");
        }
        if (dto.getGrade() == null || dto.getGrade() < 1 || dto.getGrade() > 3) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "层级必须为1、2或3");
        }
        if (StrUtil.isBlank(dto.getPname())) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "课程计划名称不能为空");
        }
        if (dto.getGrade() == 1) {
            if (dto.getParentid() == null || dto.getParentid() != 0L) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "一级计划父ID必须为0");
            }
        } else {
            if (dto.getParentid() == null || dto.getParentid() <= 0) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "节或小节必须指定父节点");
            }
            Teachplan parent = this.getById(dto.getParentid());
            if (parent == null || !dto.getCourseId().equals(parent.getCourseId())) {
                throw new MyBusinessException(ResultCodeEnum.DATA_NOT_FOUND, "父节点不存在或不属于该课程");
            }
            if (parent.getGrade() == null || parent.getGrade() != dto.getGrade() - 1) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "父节点层级不匹配");
            }
        }
        // 新增
        if (dto.getId() == null) {
            // 查询最大排序
            Integer maxOrder = this.lambdaQuery()
                    .eq(Teachplan::getCourseId, dto.getCourseId())
                    .eq(Teachplan::getParentid, dto.getParentid())
                    .list()
                    .stream()
                    .map(Teachplan::getOrderby)
                    .filter(Objects::nonNull)
                    .max(Integer::compareTo)
                    .orElse(0);
            Teachplan entity = new Teachplan();
            BeanUtils.copyProperties(dto, entity);
            // 默认排序 +1
            entity.setOrderby(maxOrder + 1);
            entity.setStatus(1);
            int n = baseMapper.insert(entity);
            if (n <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "新增教学计划失败");
            }
        } else {
            // 修改
            Teachplan exist = this.getById(dto.getId());
            if (exist == null) {
                throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND, "教学计划不存在");
            }
            if (!dto.getCourseId().equals(exist.getCourseId())) {
                throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "禁止跨课程修改计划");
            }
            BeanUtils.copyProperties(dto, exist);
            int n = baseMapper.updateById(exist);
            if (n <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "修改教学计划失败");
            }
        }
    }
}



