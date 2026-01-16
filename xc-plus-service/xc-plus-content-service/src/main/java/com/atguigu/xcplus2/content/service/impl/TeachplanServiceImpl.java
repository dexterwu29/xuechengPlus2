package com.atguigu.xcplus2.content.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.content.mapper.CourseBaseMapper;
import com.atguigu.xcplus2.content.mapper.TeachplanMapper;
import com.atguigu.xcplus2.content.mapper.TeachplanMediaMapper;
import com.atguigu.xcplus2.content.service.TeachplanService;
import com.atguigu.xcplus2.model.dto.content.TeachplanMediaBindDto;
import com.atguigu.xcplus2.model.dto.content.TeachplanSaveDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import com.atguigu.xcplus2.model.entity.content.Teachplan;
import com.atguigu.xcplus2.model.entity.content.TeachplanMedia;
import com.atguigu.xcplus2.model.vo.content.TeachplanTreeVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 15858
 * @description 针对表【teachplan(课程计划)】的数据库操作Service实现
 * @createDate 2026-01-06 18:43:30
 */
@Slf4j
@Service
public class TeachplanServiceImpl extends ServiceImpl<TeachplanMapper, Teachplan>
        implements TeachplanService {

    @Resource
    private TeachplanMediaMapper teachplanMediaMapper;

    @Resource
    private CourseBaseMapper courseBaseMapper;

    /**
     * 查询课程教学计划，树形结构
     *
     * @param courseId 课程ID
     * @return
     */
    @Override
    public List<TeachplanTreeVo> queryTeachplanByTree(Long courseId) {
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

    /**
     * 将指定ID的教学计划向上移动一个位置
     *
     * @param id 要移动的教学计划ID
     */
    @Override
    public void moveUp(Long id) {
        move(id, true);
    }

    /**
     * 将指定ID的教学计划向下移动一个位置
     *
     * @param id 要移动的教学计划ID
     */
    @Override
    public void moveDown(Long id) {
        move(id, false);
    }

    /**
     * 移动教学计划的位置（上移或下移）
     *
     * @param id 要移动的教学计划ID
     * @param up true表示上移，false表示下移
     */
    private void move(Long id, boolean up) {
        // 根据ID获取教学计划对象
        Teachplan plan = this.getById(id);
        if (plan == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND, "教学计划不存在");
        }

        // 查询同级兄弟节点并按排序字段升序排列
        List<Teachplan> siblings = this.lambdaQuery()
                .eq(Teachplan::getCourseId, plan.getCourseId())
                .eq(Teachplan::getParentid, plan.getParentid())
                .orderByAsc(Teachplan::getOrderby)
                .list();
        if (siblings == null || siblings.isEmpty()) {
            throw new MyBusinessException(ResultCodeEnum.DATA_NOT_FOUND, "兄弟节点不存在");
        }

        // 查找当前节点在兄弟节点中的索引位置
        int index = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (Objects.equals(siblings.get(i).getId(), id)) {
                index = i;
                break;
            }
        }

        // 计算目标位置索引
        int target = up ? index - 1 : index + 1;
        if (index < 0 || target < 0) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "已位于顶部，无法上移");
        }
        if (target >= siblings.size()) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "已位于底部，无法下移");
        }

        // 交换两个节点的排序值
        Teachplan a = siblings.get(index);
        Teachplan b = siblings.get(target);
        Integer ao = a.getOrderby() == null ? 0 : a.getOrderby();
        Integer bo = b.getOrderby() == null ? 0 : b.getOrderby();
        a.setOrderby(bo);
        b.setOrderby(ao);

        // 更新数据库中两个节点的排序值
        int n1 = baseMapper.updateById(a);
        int n2 = baseMapper.updateById(b);
        if (n1 <= 0 || n2 <= 0) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, up ? "上移动作失败" : "下移动作失败");
        }
    }

    @Override
    public void deleteTeachplan(Long id, Long operatorId) {
        if (operatorId == null || operatorId <= 0) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "没有删除权限");
        }
        Teachplan plan = this.getById(id);
        if (plan == null) {
            throw new MyBusinessException(ResultCodeEnum.RESOURCE_NOT_FOUND, "教学计划不存在");
        }
        // PDF要求：课程未提交方可删除
        CourseBase courseBase = courseBaseMapper.selectById(plan.getCourseId());
        if (courseBase == null) {
            throw new MyBusinessException(ResultCodeEnum.DATA_NOT_FOUND, "课程不存在");
        }
        if (!"202002".equals(courseBase.getAuditStatus())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "课程不是“未提交”状态，禁止删除教学计划");
        }
        Long courseId = plan.getCourseId();
        List<Teachplan> plans = this.lambdaQuery().eq(Teachplan::getCourseId, courseId).list();
        Map<Long, List<Teachplan>> childrenMap = new HashMap<>();
        for (Teachplan p : plans) {
            childrenMap.computeIfAbsent(p.getParentid(), k -> new ArrayList<>()).add(p);
        }
        // 规则：若为章，必须无子节
        if (Objects.equals(plan.getGrade(), 1)) {
            List<Teachplan> children = childrenMap.get(plan.getId());
            if (children != null && !children.isEmpty()) {
                throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "该章存在子节，无法删除");
            }
        }
        // 收集待删除的id（节需删除其子小节与媒资）
        List<Long> ids = new ArrayList<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(id);
        while (!stack.isEmpty()) {
            Long pid = stack.pop();
            ids.add(pid);
            List<Teachplan> children = childrenMap.get(pid);
            if (children != null) {
                for (Teachplan c : children) {
                    stack.push(c.getId());
                }
            }
        }
        if (!ids.isEmpty()) {
            // 删除媒资
            teachplanMediaMapper.delete(new LambdaQueryWrapper<TeachplanMedia>().in(TeachplanMedia::getTeachplanId, ids));
            // 删除计划
            baseMapper.deleteBatchIds(ids);
        }
        // 规整剩余兄弟排序（可选）
        List<Teachplan> siblings = this.lambdaQuery()
                .eq(Teachplan::getCourseId, courseId)
                .eq(Teachplan::getParentid, plan.getParentid())
                .orderByAsc(Teachplan::getOrderby)
                .list();
        int order = 1;
        for (Teachplan s : siblings) {
            s.setOrderby(order++);
            baseMapper.updateById(s);
        }
    }

    // ==================== 公共方法 ====================

    /**
     * 校验并获取教学计划
     *
     * @param teachplanId 教学计划ID
     * @return 教学计划对象
     * @throws MyBusinessException 参数不合法或计划不存在
     */
    private Teachplan getAndValidateTeachplan(Long teachplanId) {
        // 参数校验
        if (teachplanId == null || teachplanId <= 0) {
            log.warn("教学计划ID不合法: {}", teachplanId);
            throw new MyBusinessException(
                    ResultCodeEnum.PARAM_VALIDATION_FAILED,
                    "教学计划ID不合法"
            );
        }

        // 查询教学计划
        Teachplan plan = this.getById(teachplanId);
        if (plan == null) {
            log.warn("教学计划不存在: {}", teachplanId);
            throw new MyBusinessException(
                    ResultCodeEnum.RESOURCE_NOT_FOUND,
                    "教学计划不存在"
            );
        }

        return plan;
    }

    /**
     * 校验媒资ID
     *
     * @param mediaId 媒资ID
     * @throws MyBusinessException 参数不合法
     */
    private void validateMediaId(String mediaId) {
        if (StrUtil.isBlank(mediaId)) {
            log.warn("媒资文件ID为空");
            throw new MyBusinessException(
                    ResultCodeEnum.PARAM_VALIDATION_FAILED,
                    "媒资文件ID不能为空"
            );
        }
    }

    /**
     * 删除教学计划的媒资绑定
     *
     * @param teachplanId 教学计划ID
     * @param mediaId     媒资ID（可选，为null时删除所有绑定）
     * @return 删除的记录数
     */
    private int deleteTeachplanMediaBinding(Long teachplanId, String mediaId) {
        LambdaQueryWrapper<TeachplanMedia> wrapper = new LambdaQueryWrapper<TeachplanMedia>()
                .eq(TeachplanMedia::getTeachplanId, teachplanId);

        if (StrUtil.isNotBlank(mediaId)) {
            wrapper.eq(TeachplanMedia::getMediaId, mediaId);
        }

        int count = teachplanMediaMapper.delete(wrapper);
        log.debug("删除媒资绑定，teachplanId: {}, mediaId: {}, 删除数量: {}",
                teachplanId, mediaId, count);

        return count;
    }

    // ==================== 业务方法 ====================

    /**
     * 绑定媒资到教学计划
     *
     * @param dto 绑定信息
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void associationMedia(TeachplanMediaBindDto dto) {
        log.info("开始绑定媒资，teachplanId: {}, mediaId: {}",
                dto.getTeachplanId(), dto.getMediaId());

        // 1. 校验并获取教学计划
        Teachplan plan = getAndValidateTeachplan(dto.getTeachplanId());

        // 2. 校验层级（业务特有逻辑）
        if (plan.getGrade() == null || plan.getGrade() != 2) {
            log.warn("教学计划层级不符合要求，teachplanId: {}, grade: {}",
                    dto.getTeachplanId(), plan.getGrade());
            throw new MyBusinessException(
                    ResultCodeEnum.OPERATION_NOT_ALLOWED,
                    "仅允许将媒资绑定到小节（层级2）"
            );
        }

        // 3. 删除旧绑定
        deleteTeachplanMediaBinding(dto.getTeachplanId(), null);

        // 4. 新增绑定
        TeachplanMedia entity = new TeachplanMedia();
        BeanUtils.copyProperties(dto, entity);
        entity.setCourseId(plan.getCourseId());
        entity.setMediaFilename(dto.getFileName());
        entity.setCreatePeople("system");

        int rows = teachplanMediaMapper.insert(entity);
        if (rows <= 0) {
            log.error("绑定媒资失败，teachplanId: {}, mediaId: {}",
                    dto.getTeachplanId(), dto.getMediaId());
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "绑定媒资失败"
            );
        }

        log.info("媒资绑定成功，teachplanId: {}, mediaId: {}",
                dto.getTeachplanId(), dto.getMediaId());
    }

    /**
     * 删除教学计划的媒资绑定
     *
     * @param teachplanId 教学计划ID
     * @param mediaId     媒资文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteMedia(Long teachplanId, String mediaId) {
        log.info("开始删除媒资绑定，teachplanId: {}, mediaId: {}",
                teachplanId, mediaId);

        // 1. 校验参数
        getAndValidateTeachplan(teachplanId);
        validateMediaId(mediaId);

        // 2. 删除绑定
        int result = deleteTeachplanMediaBinding(teachplanId, mediaId);

        if (result <= 0) {
            log.warn("未找到媒资绑定关系，teachplanId: {}, mediaId: {}",
                    teachplanId, mediaId);
            throw new MyBusinessException(
                    ResultCodeEnum.DATA_NOT_FOUND,
                    "未找到对应的媒资绑定关系"
            );
        }

        log.info("媒资绑定删除成功，teachplanId: {}, mediaId: {}, 删除数量: {}",
                teachplanId, mediaId, result);
    }
}
