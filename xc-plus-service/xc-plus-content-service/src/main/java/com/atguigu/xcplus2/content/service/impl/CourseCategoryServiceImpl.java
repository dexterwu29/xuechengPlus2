package com.atguigu.xcplus2.content.service.impl;

import com.atguigu.xcplus2.content.mapper.CourseCategoryMapper;
import com.atguigu.xcplus2.content.service.CourseCategoryService;
import com.atguigu.xcplus2.model.entity.content.CourseCategory;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author 15858
 * @description 针对表【course_category(课程分类)】的数据库操作Service实现
 * @createDate 2026-01-06 18:43:30
 */
@Service
public class CourseCategoryServiceImpl extends ServiceImpl<CourseCategoryMapper, CourseCategory>
        implements CourseCategoryService {

    /**
     * 查询课程分类，树状结构
     *
     * @return
     */
    @Override
    public List<CourseCategory> queryCourseCategoryByTree() {
        // 1. 查出所有分类
        List<CourseCategory> entities = baseMapper.selectList(null);

        if (entities == null || entities.isEmpty()) return new ArrayList<>();

        // 2. 建立索引 Map<id, CourseCategory>
        Map<String, CourseCategory> categoryMap = entities.stream()
                .collect(Collectors.toMap(CourseCategory::getId, category -> category));

        // 3. 建立父子关系
        List<CourseCategory> roots = new ArrayList<>();
        for (CourseCategory category : entities) {
            String parentId = category.getParentid();
            // 根节点判断：如果父节点ID为1（根据学成在线业务规则，根节点ID通常为"1"），则为根节点
            if ("1".equals(parentId)) {
                roots.add(category);
            } else {
                CourseCategory parent = categoryMap.get(parentId);
                // 添加子节点
                if (parent != null) {
                    if (parent.getChildrenTreeNodes() == null) {
                        parent.setChildrenTreeNodes(new ArrayList<>());
                    }
                    parent.getChildrenTreeNodes().add(category);
                }
            }
        }

        // 4. 排序
        sort(roots);

        return roots;
    }

    /**
     * 递归排序
     */
    private void sort(List<CourseCategory> nodes) {
        if (nodes == null || nodes.isEmpty()) return;

        nodes.sort((a, b) -> {
            int sa = (a.getOrderby() == null) ? 0 : a.getOrderby();
            int sb = (b.getOrderby() == null) ? 0 : b.getOrderby();
            return sa - sb;
        });

        for (CourseCategory node : nodes) {
            sort(node.getChildrenTreeNodes());
        }
    }
}
