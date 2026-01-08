package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.content.service.TeachplanService;
import com.atguigu.xcplus2.model.dto.content.TeachplanSaveDto;
import com.atguigu.xcplus2.model.vo.content.TeachplanTreeVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "课程教学计划接口")
@RestController
public class TeachplanController {

    @Resource
    private TeachplanService teachplanService;

    @ApiOperation("查询课程教学计划树")
    @GetMapping("/teachplan/{courseId}/tree-nodes")
    public List<TeachplanTreeVo> queryTreeNodes(@PathVariable Long courseId) {
        return teachplanService.queryTeachplanByTree(courseId);
    }

    @ApiOperation("课程计划创建或修改")
    @PostMapping("/teachplan")
    public void saveTeachplan(@RequestBody @Validated TeachplanSaveDto teachplan) {
        teachplanService.saveTeachplan(teachplan);
    }

    @ApiOperation("课程计划上移")
    @PostMapping("/teachplan/moveup/{id}")
    public void moveUp(@PathVariable Long id) {
        teachplanService.moveUp(id);
    }

    @ApiOperation("课程计划下移")
    @PostMapping("/teachplan/movedown/{id}")
    public void moveDown(@PathVariable Long id) {
        teachplanService.moveDown(id);
    }

    @ApiOperation("删除课程计划（级联删除子节点与媒资）")
    @DeleteMapping("/teachplan/{id}")
    public void deleteTeachplan(@PathVariable Long id) {
        Long operatorId = 1232141425L; // 简单鉴权：模拟当前执行者ID
        teachplanService.deleteTeachplan(id, operatorId);
    }
}
