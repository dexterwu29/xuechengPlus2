package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;

/**
 * 添加课程dto
 */
@Data
@ApiModel(value = "AddCourseDto", description = "新增课程基本信息")
public class AddCourseDto {

    @ApiModelProperty(value = "课程名称", required = true)
    @NotEmpty(message = "新增课程名称不能为空")
    private String name;

    @ApiModelProperty(value = "适用人群", required = true)
    @NotEmpty(message = "适用人群不能为空")
    @Size(message = "适用人群内容过少", min = 10)
    private String users;

    @ApiModelProperty(value = "课程标签")
    private String tags;

    @ApiModelProperty(value = "大分类", required = true)
    @NotEmpty(message = "课程分类不能为空")
    private String mt;

    @ApiModelProperty(value = "小分类", required = true)
    @NotEmpty(message = "课程分类不能为空")
    private String st;

    @ApiModelProperty(value = "课程等级", required = true)
    @NotEmpty(message = "课程等级不能为空")
    private String grade;

    @ApiModelProperty(value = "教学模式（common普通，record 录播，live直播等）", required = true)
    @NotEmpty(message = "教学模式不能为空")
    private String teachmode;

    @ApiModelProperty(value = "课程介绍")
    @Size(message = "课程介绍内容过少", min = 10)
    private String description;

    @ApiModelProperty(value = "课程图片", required = true)
    private String pic;

}
