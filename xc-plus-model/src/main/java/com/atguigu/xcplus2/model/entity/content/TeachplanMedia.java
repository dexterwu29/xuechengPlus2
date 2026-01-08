package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@ApiModel(value = "TeachplanMedia", description = "教学计划媒资关系实体")
@TableName(value = "teachplan_media")
@Data
public class TeachplanMedia implements Serializable {
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    @ApiModelProperty(value = "记录ID")
    private Long id;

    @ApiModelProperty(value = "媒资文件ID")
    private String mediaId;

    @ApiModelProperty(value = "教学计划ID")
    private Long teachplanId;

    @ApiModelProperty(value = "课程ID")
    private Long courseId;

    @ApiModelProperty(value = "媒资文件名称")
    private String mediaFilename;

    @ApiModelProperty(value = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    @ApiModelProperty(value = "创建人")
    private String createPeople;

    @ApiModelProperty(value = "修改人")
    private String changePeople;
}
