package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.content.service.TeachplanService;
import com.atguigu.xcplus2.model.dto.content.TeachplanSaveDto;
import com.atguigu.xcplus2.model.vo.content.TeachplanTreeVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

@Api(tags = "课程教学计划接口")
@RestController
public class TeachplanController {

    @Resource
    private TeachplanService teachplanService;

    @ApiOperation("查询课程教学计划树")
    @GetMapping("/teachplan/{courseId}/tree-nodes")
    public List<TeachplanTreeVo> getTreeNodes(@PathVariable Long courseId) {
        return teachplanService.queryTeachplanTreeByTree(courseId);
    }

    @ApiOperation("课程计划创建或修改")
    @PostMapping("/teachplan")
    public void saveTeachplan(@RequestBody @Validated TeachplanSaveDto teachplan) {
        teachplanService.saveTeachplan(teachplan);
    }
}
