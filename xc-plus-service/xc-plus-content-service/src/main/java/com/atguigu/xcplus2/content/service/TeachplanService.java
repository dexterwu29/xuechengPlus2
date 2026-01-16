package com.atguigu.xcplus2.content.service;

import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.model.dto.content.TeachplanMediaBindDto;
import com.atguigu.xcplus2.model.dto.content.TeachplanSaveDto;
import com.atguigu.xcplus2.model.entity.content.Teachplan;
import com.atguigu.xcplus2.model.vo.content.TeachplanTreeVo;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【teachplan(课程计划)】的数据库操作Service
 * @createDate 2026-01-06 18:43:30
 */
public interface TeachplanService extends IService<Teachplan> {

    /**
     * 查询课程教学计划，树形结构
     *
     * @param courseId 课程ID
     * @return 树节点列表
     */
    List<TeachplanTreeVo> queryTeachplanByTree(Long courseId);

    /**
     * 课程计划创建或修改
     *
     * @param dto 保存请求
     */
    void saveTeachplan(TeachplanSaveDto dto);

    /**
     * 课程计划上移
     *
     * @param id 教学计划ID
     */
    void moveUp(Long id);

    /**
     * 课程计划下移
     *
     * @param id 教学计划ID
     */
    void moveDown(Long id);

    /**
     * 删除课程计划（章/节），级联删除子节点与媒资
     *
     * @param id         教学计划ID
     * @param operatorId 执行者ID（做简单鉴权）
     */
    void deleteTeachplan(Long id, Long operatorId);

    /**
     * 绑定媒资到教学计划
     *
     * @param dto 绑定信息，包含教学计划ID、媒资ID、文件名等
     * @throws MyBusinessException 参数校验失败、教学计划不存在、层级不符合要求等
     */
    void associationMedia(TeachplanMediaBindDto dto);

    /**
     * 删除教学计划的媒资绑定
     *
     * @param teachplanId 教学计划ID，必须为正整数
     * @param mediaId     媒资文件ID，不能为空
     * @throws MyBusinessException 参数校验失败、教学计划不存在、绑定关系不存在等
     */
    void deleteMedia(Long teachplanId, String mediaId);
}
