package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@ApiModel(description = "课程基本信息")
@TableName(value = "course_base")
@Data
public class CourseBase implements Serializable {

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(type = IdType.AUTO)
    private Long id;

    @ApiModelProperty("机构ID")
    private Long companyId;

    @ApiModelProperty("机构名称")
    private String companyName;

    @ApiModelProperty("课程名称")
    private String name;

    @ApiModelProperty("适用人群")
    private String users;

    @ApiModelProperty("课程标签")
    private String tags;

    @ApiModelProperty("课程大分类")
    private String mt;

    @ApiModelProperty("课程小分类")
    private String st;

    @ApiModelProperty("课程等级")
    private String grade;

    @ApiModelProperty("教学模式(common普通，record 录播，live直播等）")
    private String teachmode;

    @ApiModelProperty("课程介绍")
    private String description;

    @ApiModelProperty("课程图片")
    private String pic;

    @ApiModelProperty("创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    @ApiModelProperty("修改时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date changeDate;

    @ApiModelProperty("创建人")
    private String createPeople;

    @ApiModelProperty("更新人")
    private String changePeople;

    @ApiModelProperty("审核状态")
    private String auditStatus;

    @ApiModelProperty("课程发布状态 未发布  已发布 下线")
    private String status;
}