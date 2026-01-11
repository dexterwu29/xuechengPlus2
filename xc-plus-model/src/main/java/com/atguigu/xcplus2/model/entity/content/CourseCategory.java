package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@ApiModel(description = "课程分类")
@TableName(value = "course_category")
@Data
public class CourseCategory implements Serializable {

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId
    private String id;

    @ApiModelProperty("分类名称")
    private String name;

    @ApiModelProperty("分类标签")
    private String label;

    @ApiModelProperty("父结点ID")
    private String parentid;

    @ApiModelProperty("是否显示")
    private Integer isShow;

    @ApiModelProperty("排序字段")
    private Integer orderby;

    @ApiModelProperty("是否叶子")
    private Integer isLeaf;

    @ApiModelProperty("子结点")
    @TableField(exist = false)
    private List<CourseCategory> childrenTreeNodes;
}