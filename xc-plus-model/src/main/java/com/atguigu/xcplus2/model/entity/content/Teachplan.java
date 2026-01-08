package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

@ApiModel(value = "Teachplan", description = "课程教学计划实体")
@TableName(value = "teachplan")
@Data
public class Teachplan implements Serializable {
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "教学计划ID")
    @TableId(type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "教学计划名称")
    private String pname;

    @ApiModelProperty(value = "父节点ID")
    private Long parentid;

    @ApiModelProperty(value = "层级：1章、2节、3小节")
    private Integer grade;

    @ApiModelProperty(value = "媒资类型：1视频、2文档")
    private String mediaType;

    @ApiModelProperty(value = "开始时间")
    private LocalDateTime startTime;

    @ApiModelProperty(value = "结束时间")
    private LocalDateTime endTime;

    @ApiModelProperty(value = "描述：章节及课程时介绍")
    private String description;

    @ApiModelProperty(value = "时长，单位时:分:秒")
    private String timelength;

    @ApiModelProperty(value = "排序字段")
    private Integer orderby;

    @ApiModelProperty(value = "课程ID")
    private Long courseId;

    @ApiModelProperty(value = "课程发布ID")
    private Long coursePubId;

    @ApiModelProperty(value = "状态：1正常 0删除")
    private Integer status;

    @ApiModelProperty(value = "是否支持试学或预览（试看）")
    private String isPreview;

    @ApiModelProperty(value = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    @ApiModelProperty(value = "修改时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date changeDate;
}
