package com.atguigu.xcplus2.content.service;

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
    List<TeachplanTreeVo> queryTeachplanTreeByTree(Long courseId);

    /**
     * 课程计划创建或修改
     *
     * @param dto 保存请求
     */
    void saveTeachplan(TeachplanSaveDto dto);
}
