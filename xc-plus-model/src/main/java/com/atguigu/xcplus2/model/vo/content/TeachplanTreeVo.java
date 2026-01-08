package com.atguigu.xcplus2.model.vo.content;

import com.atguigu.xcplus2.model.entity.content.Teachplan;
import com.atguigu.xcplus2.model.entity.content.TeachplanMedia;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 教学计划树节点VO（包含教学计划信息+叶子节点媒资信息）
 */
@ApiModel(value = "TeachplanTreeVo", description = "教学计划树节点VO")
@Data
public class TeachplanTreeVo extends Teachplan {

    @ApiModelProperty(value = "子节点集合")
    private List<TeachplanTreeVo> teachPlanTreeNodes;

    @ApiModelProperty(value = "叶子节点媒资信息")
    private TeachplanMedia teachplanMedia;
}

